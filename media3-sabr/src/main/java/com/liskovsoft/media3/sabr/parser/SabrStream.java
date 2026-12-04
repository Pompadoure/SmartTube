package com.liskovsoft.media3.sabr.parser;

import androidx.annotation.NonNull;

import androidx.media3.extractor.ExtractorInput;
import com.liskovsoft.media3.sabr.parser.exceptions.MediaSegmentMismatchError;
import com.liskovsoft.media3.sabr.parser.exceptions.SabrStreamError;
import com.liskovsoft.media3.sabr.parser.models.FormatSelector;
import com.liskovsoft.media3.sabr.parser.parts.FormatInitializedSabrPart;
import com.liskovsoft.media3.sabr.parser.parts.MediaSeekSabrPart;
import com.liskovsoft.media3.sabr.parser.parts.MediaSegmentDataSabrPart;
import com.liskovsoft.media3.sabr.parser.parts.MediaSegmentEndSabrPart;
import com.liskovsoft.media3.sabr.parser.parts.MediaSegmentInitSabrPart;
import com.liskovsoft.media3.sabr.parser.parts.PoTokenStatusSabrPart;
import com.liskovsoft.media3.sabr.parser.parts.RefreshPlayerResponseSabrPart;
import com.liskovsoft.media3.sabr.parser.parts.SabrPart;
import com.liskovsoft.media3.sabr.parser.results.ProcessFormatInitializationMetadataResult;
import com.liskovsoft.media3.sabr.parser.results.ProcessMediaEndResult;
import com.liskovsoft.media3.sabr.parser.results.ProcessMediaHeaderResult;
import com.liskovsoft.media3.sabr.parser.results.ProcessMediaResult;
import com.liskovsoft.media3.sabr.parser.results.ProcessStreamProtectionStatusResult;
import com.liskovsoft.media3.sabr.parser.ump.UMPDecoder;
import com.liskovsoft.media3.sabr.parser.ump.UMPPart;
import com.liskovsoft.media3.sabr.parser.ump.UMPPartId;
import com.liskovsoft.media3.sabr.protos.videostreaming.FormatInitializationMetadata;
import com.liskovsoft.media3.sabr.protos.videostreaming.LiveMetadata;
import com.liskovsoft.media3.sabr.protos.videostreaming.MediaHeader;
import com.liskovsoft.media3.sabr.protos.videostreaming.NextRequestPolicy;
import com.liskovsoft.media3.sabr.protos.videostreaming.ReloadPlayerResponse;
import com.liskovsoft.media3.sabr.protos.videostreaming.SabrContextSendingPolicy;
import com.liskovsoft.media3.sabr.protos.videostreaming.SabrContextUpdate;
import com.liskovsoft.media3.sabr.protos.videostreaming.SabrError;
import com.liskovsoft.media3.sabr.protos.videostreaming.SabrRedirect;
import com.liskovsoft.media3.sabr.protos.videostreaming.SabrSeek;
import com.liskovsoft.media3.sabr.protos.videostreaming.StreamProtectionStatus;
import com.liskovsoft.media3.sabr.protos.videostreaming.StreamerContext;
import com.liskovsoft.media3.sabr.protos.videostreaming.StreamerContext.ClientInfo;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.sharedutils.querystringparser.UrlQueryString;
import com.liskovsoft.sharedutils.querystringparser.UrlQueryStringFactory;

import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class SabrStream {
    private static final String TAG = SabrStream.class.getSimpleName();
    private static final boolean VERBOSE = false; // JoTube: hundreds of lines a second during playback (CPU on weak boxes)
    private static final java.util.Set<Integer> loggedUnknownParts = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private final int[] KNOWN_PARTS = {
            UMPPartId.MEDIA_HEADER,
            UMPPartId.MEDIA,
            UMPPartId.MEDIA_END,
            UMPPartId.STREAM_PROTECTION_STATUS,
            UMPPartId.SABR_REDIRECT,
            UMPPartId.FORMAT_INITIALIZATION_METADATA,
            UMPPartId.NEXT_REQUEST_POLICY,
            //UMPPartId.LIVE_METADATA,
            //UMPPartId.SABR_SEEK,
            UMPPartId.SABR_ERROR,
            UMPPartId.SABR_CONTEXT_UPDATE,
            UMPPartId.SABR_CONTEXT_SENDING_POLICY,
            UMPPartId.RELOAD_PLAYER_RESPONSE,
            //UMPPartId.SNACKBAR_MESSAGE // ???
    };
    private final int[] IGNORED_PARTS = {
            UMPPartId.REQUEST_IDENTIFIER,
            UMPPartId.REQUEST_CANCELLATION_POLICY,
            UMPPartId.PLAYBACK_START_POLICY,
            UMPPartId.ALLOWED_CACHED_FORMATS,
            UMPPartId.PAUSE_BW_SAMPLING_HINT,
            UMPPartId.START_BW_SAMPLING_HINT,
            UMPPartId.REQUEST_PIPELINING,
            UMPPartId.SELECTABLE_FORMATS,
            UMPPartId.PREWARM_CONNECTION,
    };
    private final UMPDecoder decoder;
    private final SabrProcessor processor;
    private final NoSegmentsTracker noNewSegmentsTracker;
    private final Set<Integer> unknownPartTypes;
    private int sqMismatchForwardCount;
    private int sqMismatchBacktrackCount;
    private boolean receivedNewSegments;
    private String url;
    private List<? extends  SabrPart> multiResult = null;
    // JoTube: init-only load state (see setInitLoad())
    private volatile boolean initLoad;
    private boolean initSegmentEnded;
    private boolean policyReceivedInInitLoad;

    private static class NoSegmentsTracker {
        public int consecutiveRequests = 0;
        public float timestampStarted = -1;
        public int liveHeadSegmentStarted = -1;

        public void reset() {
             consecutiveRequests = 0;
             timestampStarted = -1;
             liveHeadSegmentStarted = -1;
        }

        public void increment(int liveHeadSegment) {
            if (consecutiveRequests == 0) {
                timestampStarted = System.currentTimeMillis() * 1_000;
                liveHeadSegmentStarted = liveHeadSegment;
            }
            consecutiveRequests += 1;
        }
    }

    public SabrStream(
            @NonNull String serverAbrStreamingUrl,
            @NonNull String videoPlaybackUstreamerConfig,
            @NonNull ClientInfo clientInfo,
            int liveSegmentTargetDurationSec,
            int liveSegmentTargetDurationToleranceMs,
            long startTimeMs,
            String poToken,
            boolean postLive,
            String videoId,
            long durationMs) {
        decoder = new UMPDecoder();
        processor = new SabrProcessor(
                videoPlaybackUstreamerConfig,
                clientInfo,
                liveSegmentTargetDurationSec,
                liveSegmentTargetDurationToleranceMs,
                startTimeMs,
                poToken,
                postLive,
                videoId,
                durationMs
        );
        url = serverAbrStreamingUrl;

        // Whether we got any new (not consumed) segments in the request
        noNewSegmentsTracker = new NoSegmentsTracker();
        unknownPartTypes = new HashSet<>();

        sqMismatchBacktrackCount = 0;
        sqMismatchForwardCount = 0;
    }


    /**
     * JoTube: marks the next request as the initialization one (only the format info is needed from it).<br/>
     * The server also pushes media in the init response. The init chunk only needs the init segment, but the extractor
     * used to read (and drop) the whole response before the real media request could start (~1.5 s on a 1080p video).
     * While this flag is set the stream ends right after the init segment, once a fresh NextRequestPolicy (playback cookie)
     * was received. Otherwise (no init segment, no policy) the response is read to the end as before.
     */
    public void setInitLoad(boolean initLoad) {
        initSegmentEnded = false;
        policyReceivedInInitLoad = false;
        this.initLoad = initLoad;
    }

    public SabrPart parse(@NonNull ExtractorInput extractorInput) {
        if (initLoad && initSegmentEnded && policyReceivedInInitLoad) {
            Log.d(TAG, "Init segment is read. Skipping the rest of the init response.");
            return null;
        }

        SabrPart result = null;

        while (result == null && (multiResult == null || multiResult.isEmpty())) {
            UMPPart part = nextKnownUMPPart(extractorInput);

            if (part == null) {
                break;
            }

            result = parsePart(part);

            if (initLoad && result instanceof MediaSegmentEndSabrPart && ((MediaSegmentEndSabrPart) result).isInitSegment) {
                initSegmentEnded = true;
            }

            if (result == null) {
                multiResult = parseMultiPart(part);
            }
        }

        return result != null ? result : multiResult != null && !multiResult.isEmpty() ? multiResult.remove(0) : null;
    }

    public void reset() {
        noNewSegmentsTracker.reset();
    }

    /**
     * Another response is read before the last one was read to its end (see SabrExtractorInput#init): parts parsed
     * from the last one and not taken yet don't belong to this one
     */
    public void onNewResponse() {
        multiResult = null;
    }

    public void reset(int iTag) {
        processor.reset(iTag);
    }

    public FormatSelector getFormatSelector() {
        return processor.getFormatSelector();
    }

    public void setFormatSelector(FormatSelector formatSelector) {
        processor.setFormatSelector(formatSelector);
    }

    public long getSegmentStartTimeMs(int iTag) {
        return processor.getSegmentStartTimeMs(iTag);
    }

    /**
     * How far below the video's total duration (in ms) a seek target should be clamped when it
     * would otherwise land at/past the end (see DefaultSabrChunkSource.getAdjustedSeekPositionUs()).
     * Based on the same live-segment-target-duration estimate SabrProcessor uses for a segment's own duration.
     * <p/>
     * Currently unused - the fixed constant in DefaultSabrChunkSource was consistently smaller
     * (safer) on tested content. Kept for future use.
     */
    public long getEndOfStreamSeekToleranceMs() {
        return processor.getLiveSegmentTargetDurationSec() * 1_000L
                - processor.getLiveSegmentTargetDurationToleranceMs();
    }

    public long getSegmentDurationMs(int iTag) {
        return processor.getSegmentDurationMs(iTag);
    }

    public int getBackoffTimeMs() {
        return processor.getBackoffTimeMs();
    }

    public MediaHeader getInitializedFormat(int iTag) {
        return processor.getInitializedFormats().get(iTag);
    }

    public StreamerContext createStreamerContext() {
        return processor.createStreamerContext();
    }

    private SabrPart parsePart(UMPPart part) {
        switch (part.partId) {
            case UMPPartId.MEDIA_HEADER:
                return processMediaHeader(part);
            case UMPPartId.MEDIA:
                return processMedia(part);
            case UMPPartId.MEDIA_END:
                return processMediaEnd(part);
            case UMPPartId.STREAM_PROTECTION_STATUS:
                return processStreamProtectionStatus(part);
            case UMPPartId.SABR_REDIRECT:
                processSabrRedirect(part);
                return null;
            case UMPPartId.FORMAT_INITIALIZATION_METADATA:
                return processFormatInitializationMetadata(part);
            case UMPPartId.NEXT_REQUEST_POLICY:
                processNextRequestPolicy(part);
                return null;
            case UMPPartId.SABR_ERROR:
                processSabrError(part);
                return null;
            case UMPPartId.SABR_CONTEXT_UPDATE:
                processSabrContextUpdate(part);
                return null;
            case UMPPartId.SABR_CONTEXT_SENDING_POLICY:
                processSabrContextSendingPolicy(part);
                return null;
            case UMPPartId.RELOAD_PLAYER_RESPONSE:
                return processReloadPlayerResponse(part);
        }

        if (!contains(IGNORED_PARTS, part.partId)) {
            unknownPartTypes.add(part.partId);
        }

        if (VERBOSE) Log.d(TAG, "Unhandled part type %s", part.partId);

        return null;
    }

    private List<? extends SabrPart> parseMultiPart(UMPPart part) {
        switch (part.partId) {
            case UMPPartId.LIVE_METADATA:
                return processLiveMetadata(part);
            case UMPPartId.SABR_SEEK:
                return processSabrSeek(part);
        }

        return null;
    }

    private MediaSegmentInitSabrPart processMediaHeader(UMPPart part) {
        MediaHeader mediaHeader;

        try {
            mediaHeader = MediaHeader.parseFrom(part.toStream());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }

        try {
            ProcessMediaHeaderResult result = processor.processMediaHeader(mediaHeader);

            return result.sabrPart;
        } catch (MediaSegmentMismatchError e) {
            // For livestreams, the server may not know the exact segment for a given player time.
            // For segments near stream head, it estimates using segment duration, which can cause off-by-one segment mismatches.
            // If a segment is much longer or shorter than expected, the server may return a segment ahead or behind.
            // In such cases, retry with an adjusted player time to resync.
            if (processor.isLive() && e.receivedSequenceNumber == e.expectedSequenceNumber - 1) {
                // The segment before the previous segment was possibly longer than expected.
                // Move the player time forward to try to adjust for this.;
                processor.setPlayerTimeMs(processor.getPlayerTimeMs() + processor.getLiveSegmentTargetDurationToleranceMs());
                sqMismatchForwardCount += 1;
                return null;
            } else if (processor.isLive() && e.receivedSequenceNumber == e.expectedSequenceNumber + 2) {
                // The previous segment was possibly shorter than expected
                // Move the player time backwards to try to adjust for this.
                processor.setPlayerTimeMs(Math.max(0, processor.getPlayerTimeMs() - processor.getLiveSegmentTargetDurationToleranceMs()));
                sqMismatchBacktrackCount += 1;
                return null;
            }

            throw e;
        }
    }

    private MediaSegmentDataSabrPart processMedia(UMPPart part) {
        try {
            long position = part.data.getPosition();
            long headerId = decoder.readVarInt(part.data);
            long offset = part.data.getPosition() - position;
            int contentLength = part.size - (int) offset;

            ProcessMediaResult result = processor.processMedia(headerId, contentLength, part.data);

            return result.sabrPart;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private MediaSegmentEndSabrPart processMediaEnd(UMPPart part) {
        try {
            long headerId = decoder.readVarInt(part.data);
            if (VERBOSE) Log.d(TAG, "Header ID: %s", headerId);

            ProcessMediaEndResult result = processor.processMediaEnd(headerId);

            if (result.isNewSegment) {
                receivedNewSegments = true;
            }

            return result.sabrPart;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private PoTokenStatusSabrPart processStreamProtectionStatus(UMPPart part) {
        StreamProtectionStatus sps;

        try {
            sps = StreamProtectionStatus.parseFrom(part.toStream());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }

        if (VERBOSE) Log.d(TAG, "Process StreamProtectionStatus: %s", sps);
        ProcessStreamProtectionStatusResult result = processor.processStreamProtectionStatus(sps);

        return result.sabrPart;
    }

    private void processSabrRedirect(UMPPart part) {
        SabrRedirect sabrRedirect;

        try {
            sabrRedirect = SabrRedirect.parseFrom(part.toStream());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }

        Log.d(TAG, "Process SabrRedirect: %s", sabrRedirect);

        if (!sabrRedirect.hasRedirectUrl()) {
            Log.d(TAG, "Server requested to redirect to an invalid URL");
            return;
        }

        setUrl(sabrRedirect.getRedirectUrl());
    }

    private FormatInitializedSabrPart processFormatInitializationMetadata(UMPPart part) {
        FormatInitializationMetadata fmtInitMetadata;

        try {
            fmtInitMetadata = FormatInitializationMetadata.parseFrom(part.toStream());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }

        if (VERBOSE) Log.d(TAG, "Process FormatInitializationMetadata: %s", fmtInitMetadata);
        ProcessFormatInitializationMetadataResult result = processor.processFormatInitializationMetadata(fmtInitMetadata);

        return result.sabrPart;
    }

    private void processNextRequestPolicy(UMPPart part) {
        NextRequestPolicy nextRequestPolicy;

        try {
            nextRequestPolicy = NextRequestPolicy.parseFrom(part.toStream());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }

        if (VERBOSE) Log.d(TAG, "Process NextRequestPolicy: %s", nextRequestPolicy);
        processor.processNextRequestPolicy(nextRequestPolicy);
        policyReceivedInInitLoad = true;
    }

    private void processSabrError(UMPPart part) {
        SabrError sabrError;

        try {
            sabrError = SabrError.parseFrom(part.toStream());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }

        Log.d(TAG, "Process SabrError: %s", sabrError);
        throw new SabrStreamError(String.format("SABR Protocol Error: %s", sabrError));
    }

    private void processSabrContextUpdate(UMPPart part) {
        SabrContextUpdate sabrCtxUpdate;

        try {
            sabrCtxUpdate = SabrContextUpdate.parseFrom(part.toStream());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }

        if (VERBOSE) Log.d(TAG, "Process SabrContextUpdate: %s", sabrCtxUpdate);
        processor.processSabrContextUpdate(sabrCtxUpdate);
    }

    private void processSabrContextSendingPolicy(UMPPart part) {
        SabrContextSendingPolicy sabrCtxSendingPolicy;

        try {
            sabrCtxSendingPolicy = SabrContextSendingPolicy.parseFrom(part.toStream());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }

        if (VERBOSE) Log.d(TAG, "Process SabrContextSendingPolicy: %s", sabrCtxSendingPolicy);
        processor.processSabrContextSendingPolicy(sabrCtxSendingPolicy);
    }

    /**
     * Request to reload initial player info with the token.<br/>
     * Player info url: <b>www.youtube.com/youtubei/v1/player</b><br/>
     * <pre>
     *    "playbackContext": {
     *        "reloadPlaybackContext": {
     *            "reloadPlaybackParams": {
     *                "token": reload_playback_token
     *            }
     *        }
     *    }
     * </pre>
     */
    private RefreshPlayerResponseSabrPart processReloadPlayerResponse(UMPPart part) {
        ReloadPlayerResponse reloadPlayerResponse;

        try {
            reloadPlayerResponse = ReloadPlayerResponse.parseFrom(part.toStream());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }

        Log.d(TAG, "Process ReloadPlayerResponse: %s", reloadPlayerResponse);
        return new RefreshPlayerResponseSabrPart(
                RefreshPlayerResponseSabrPart.Reason.SABR_RELOAD_PLAYER_RESPONSE,
                reloadPlayerResponse.hasReloadPlaybackParams() && reloadPlayerResponse.getReloadPlaybackParams().hasToken()
                        ? reloadPlayerResponse.getReloadPlaybackParams().getToken() : null
        );
    }

    private List<MediaSeekSabrPart> processLiveMetadata(UMPPart part) {
        LiveMetadata liveMetadata;

        try {
            liveMetadata = LiveMetadata.parseFrom(part.toStream());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }

        Log.d(TAG, "Process LiveMetadata: %s", liveMetadata);
        return processor.processLiveMetadata(liveMetadata).seekSabrParts;
    }

    private List<MediaSeekSabrPart> processSabrSeek(UMPPart part) {
        SabrSeek sabrSeek;

        try {
            sabrSeek = SabrSeek.parseFrom(part.toStream());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }

        Log.d(TAG, "Process SabrSeek: %s", sabrSeek);
        return processor.processSabrSeek(sabrSeek).seekSabrParts;
    }

    private static boolean contains(int[] array, int value) {
        for (int num : array) {
            if (num == value) {
                return true;
            }
        }
        return false;
    }

    private UMPPart nextKnownUMPPart(@NonNull ExtractorInput extractorInput) {
        UMPPart part;

        while (true) {
            part = decoder.decode(extractorInput);

            if (part == null) {
                Log.d(TAG, "The UMP stream is ended.");
                break;
            }

            // Normal reading: 47, 58. 52, 53, 42, 35, 20, 21, 22, 20...
            if (contains(KNOWN_PARTS, part.partId)) {
                if (VERBOSE) Log.d(TAG, "Found known part: id=%s, size=%s, position=%s", part.partId, part.size, part.data.getPosition());
                break;
            } else {
                String msg = String.format("Unknown part encountered: id=%s, size=%s, position=%s", part.partId, part.size, part.data.getPosition());
                if (part.partId > 100) {
                    throw new IllegalStateException(msg);
                }

                if (loggedUnknownParts.add(part.partId)) { // once per part id, not for every response
                    Log.e(TAG, msg);
                }
                part.skip(); // an essential part to continue reading
            }

            // Debug
            //Log.e(TAG, "Unknown part encountered. id: %s, size: %s, position: %s", part.partId, part.size, part.data.getPosition());
            //part.skip(); // an essential part to continue reading
        }

        return part;
    }

    public String getUrl() {
        return this.url;
    }

    public void setServerAbrStreamingUrl(String url) {
        setUrl(url);
    }

    private void setUrl(String url) {
        // JoTube: the server sometimes redirects to an http:// URL; every request to it got 403 and the video stopped
        // (device logs 2026-10-28 22:08 and 2026-10-29 17:15: 1 of 11 redirects was http, all 5 errors right after it)
        if (url != null && url.startsWith("http://")) {
            url = "https://" + url.substring("http://".length());
        }
        Log.d(TAG, "New URL: %s", url);
        UrlQueryString newQueryString = UrlQueryStringFactory.parse(url);
        UrlQueryString oldQueryString = UrlQueryStringFactory.parse(this.url);
        String bn = newQueryString.get("id");
        String bc = oldQueryString.get("id");
        if (processor.isLive() && this.url != null && !Helpers.equals(bn, bc)) {
            throw new SabrStreamError(String.format("Broadcast ID changed from %s to %s. The download will need to be restarted.", bc, bn));
        }
        this.url = url;
        if (Helpers.equals(newQueryString.get("source"), "yt_live_broadcast")) {
            processor.setLive(true);
        }
    }
}
