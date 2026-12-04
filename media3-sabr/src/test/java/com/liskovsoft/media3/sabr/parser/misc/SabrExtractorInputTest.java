package com.liskovsoft.media3.sabr.parser.misc;

import static org.junit.Assert.assertArrayEquals;

import android.net.Uri;

import androidx.media3.common.C;
import androidx.media3.datasource.ByteArrayDataSource;
import androidx.media3.datasource.DataSpec;
import androidx.media3.extractor.DefaultExtractorInput;
import androidx.media3.extractor.ExtractorInput;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.liskovsoft.media3.sabr.parser.SabrStream;
import com.liskovsoft.media3.sabr.parser.models.VideoSelector;
import com.liskovsoft.media3.sabr.parser.ump.UMPPartId;
import com.liskovsoft.media3.sabr.protos.misc.FormatId;
import com.liskovsoft.media3.sabr.protos.videostreaming.FormatInitializationMetadata;
import com.liskovsoft.media3.sabr.protos.videostreaming.MediaHeader;
import com.liskovsoft.media3.sabr.protos.videostreaming.StreamerContext.ClientInfo;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

@RunWith(AndroidJUnit4.class)
@Config(sdk = 28)
public class SabrExtractorInputTest {
    // Ported from yuliskov 716105b (only the cancelled response case)
    private static final int ITAG = 315;
    private static final byte[] INIT_DATA = {1, 2, 3, 4};
    private static final byte[] MEDIA_DATA = {5, 6, 7, 8, 9, 10};
    private static final byte[] INIT_AND_MEDIA_DATA = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10};

    /**
     * A seek cancels a chunk partway through a segment, leaving the input undisposed, and the next chunk's response is
     * read with it: it must be read from its own start, not through the cancelled response's segment.
     */
    @Test
    public void aResponseAfterACancelledOneIsReadFromItsStart() throws Exception {
        SabrExtractorInput input = new SabrExtractorInput(newStream());
        input.init(open(response()));
        input.read(new byte[2], 0, 2); // into the init segment, then cancelled

        input.init(open(response()));
        ByteArrayOutputStream result = new ByteArrayOutputStream();
        byte[] buffer = new byte[16];
        int read;

        while ((read = input.read(buffer, 0, buffer.length)) != C.RESULT_END_OF_INPUT) {
            result.write(buffer, 0, read);
        }

        input.dispose();
        assertArrayEquals(INIT_AND_MEDIA_DATA, result.toByteArray());
    }

    private static SabrStream newStream() {
        SabrStream sabrStream = new SabrStream(
                "https://rr1---sn-primary.googlevideo.com/videoplayback", "", ClientInfo.getDefaultInstance(),
                -1, -1, -1, null, false, "test", 60_000);
        sabrStream.setFormatSelector(new VideoSelector("video", false, FormatId.newBuilder().setItag(ITAG).build()));
        return sabrStream;
    }

    private static ExtractorInput open(byte[] response) throws IOException {
        ByteArrayDataSource dataSource = new ByteArrayDataSource(response);
        long length = dataSource.open(new DataSpec(Uri.parse("https://example.com/videoplayback")));
        return new DefaultExtractorInput(dataSource, 0, length);
    }

    /**
     * As the server sends it: the format's metadata, its init segment (header 0), then its first media segment (header 1)
     */
    private static byte[] response() throws IOException {
        FormatId formatId = FormatId.newBuilder().setItag(ITAG).build();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        part(out, UMPPartId.FORMAT_INITIALIZATION_METADATA, FormatInitializationMetadata.newBuilder()
                .setFormatId(formatId)
                .setMimeType("video/webm; codecs=\"vp09.00.51.08\"")
                .setEndSegmentNumber(10)
                .setDurationUnits(50_000)
                .setDurationTimescale(1_000)
                .build().toByteArray());
        segment(out, MediaHeader.newBuilder().setHeaderId(0).setFormatId(formatId).setIsInitSeg(true)
                .setContentLength(INIT_DATA.length).build(), 0, INIT_DATA);
        segment(out, MediaHeader.newBuilder().setHeaderId(1).setFormatId(formatId).setSequenceNumber(1).setStartMs(0)
                .setDurationMs(5_000).setContentLength(MEDIA_DATA.length).build(), 1, MEDIA_DATA);
        return out.toByteArray();
    }

    private static void segment(ByteArrayOutputStream out, MediaHeader header, int headerId, byte[] data)
            throws IOException {
        part(out, UMPPartId.MEDIA_HEADER, header.toByteArray());
        byte[] media = new byte[1 + data.length];
        media[0] = (byte) headerId;
        System.arraycopy(data, 0, media, 1, data.length);
        part(out, UMPPartId.MEDIA, media);
        part(out, UMPPartId.MEDIA_END, new byte[] {(byte) headerId});
    }

    /**
     * Ids and sizes below 128: a one-byte varint each
     */
    private static void part(ByteArrayOutputStream out, int partId, byte[] payload) throws IOException {
        out.write(partId);
        out.write(payload.length);
        out.write(payload);
    }
}
