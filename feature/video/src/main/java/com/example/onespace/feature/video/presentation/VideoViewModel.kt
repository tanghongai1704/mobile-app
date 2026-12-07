package com.example.onespace.feature.video.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import com.example.onespace.core.common.ContentUiState
import com.example.onespace.core.media.MediaPlaybackCoordinator
import com.example.onespace.domain.session.VideoStartPlan
import com.example.onespace.domain.session.repository.SessionPreferencesRepository
import com.example.onespace.domain.video.model.VideoQuality
import com.example.onespace.domain.video.quiz.QuizCombo
import com.example.onespace.domain.video.repository.ContinueEntry
import com.example.onespace.domain.video.usecase.GetVideo
import com.example.onespace.domain.video.usecase.ObserveContinueWatching
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/** Records key of the longest end-of-video quiz combo. */
internal const val QUIZ_COMBO_RECORD_ID = "video_quiz_combo"

@HiltViewModel
internal class VideoViewModel @Inject constructor(
    getVideo: GetVideo,
    getMusic: com.example.onespace.domain.music.usecase.GetMusic,
    getNews: com.example.onespace.domain.news.usecase.GetNews,
    observeContinue: ObserveContinueWatching,
    private val engine: MediaPlaybackCoordinator,
    preferences: SessionPreferencesRepository,
    private val viewingSession: com.example.onespace.domain.video.repository.ViewingSessionRepository,
    private val addPoints: com.example.onespace.domain.session.usecase.AddPoints,
    private val submitScore: com.example.onespace.domain.games.usecase.SubmitGameScore,
    private val extractedAudio: com.example.onespace.domain.music.repository.ExtractedAudioRepository,
    private val downloadedContent: com.example.onespace.domain.session.repository.DownloadedContentRepository
) : ViewModel() {
    private val refresh = MutableStateFlow(0)

    val uiState = combine(getVideo(), refresh) { items, _ -> ContentUiState(items = items) }
        .catch { emit(ContentUiState(error = "Không tải được danh sách video.")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ContentUiState(isLoading = true))

    /** F-VID-15: a mixed playlist lists music tracks too; the playlist screen reads this. */
    val tracks = getMusic()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList<com.example.onespace.domain.music.model.Track>())

    /** F-MUS-09: articles a mixed playlist reads aloud between videos and tracks. */
    val articles = getNews()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList<com.example.onespace.domain.news.model.Article>())

    val continueWatching = observeContinue()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList<ContinueEntry>())

    /** F-VID-05: videos actually started, with the last stop position. */
    val history = viewingSession.observeHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList<ContinueEntry>())

    /** Demo switch from Settings: feeds render their offline state while on. */
    val offline = preferences.preferences.map { it.simulateOffline }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** F-VID-02: topics picked at onboarding drive the "Dành cho bạn" section of the feed. */
    val selectedTopics = preferences.preferences.map { it.selectedTopics }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    /** F-VID-09: audio-only mode for video detail screen. */
    private val _audioOnly = MutableStateFlow(false)
    val audioOnly = _audioOnly.asStateFlow()

    fun toggleAudioOnly() { setAudioOnly(!_audioOnly.value) }

    /** F-VID-09: the shell reads this flag to render the floating music card. */
    fun setAudioOnly(value: Boolean) {
        _audioOnly.value = value
        com.example.onespace.core.designsystem.AudioOnlyState.set(value)
    }

    /** F-VID-17: playback speed, applied to the shared player. */
    private val _speed = MutableStateFlow(1f)
    val speed = _speed.asStateFlow()

    fun setSpeed(value: Float) {
        _speed.value = value
        player.playbackParameters = androidx.media3.common.PlaybackParameters(value)
    }

    /** F-VID-06: manual quality pick; "Auto" leaves the default stream in charge. */
    private val _quality = MutableStateFlow(VideoQuality.AUTO)
    val quality = _quality.asStateFlow()

    /**
     * F-VID-06: the pick is bound to the stream — when the source has a real
     * variant (test-videos 360/720, mux high/low) playback restarts on the
     * variant URL at the current position; sources without one keep playing.
     */
    fun setQuality(value: String) {
        _quality.value = value
        val playingId = engine.video.value.videoId ?: return
        val current = uiState.value.items.firstOrNull { it.id == playingId } ?: return
        val variantUrl = VideoQuality.variantUrl(current.url, value) ?: return
        if (variantUrl == current.url) return
        val wasPlaying = engine.videoPlayer.isPlaying
        engine.openVideo(
            current.copy(url = variantUrl),
            engine.videoPlayer.currentPosition,
            VideoStartPlan.Play(pauseMusic = false)
        )
        if (!wasPlaying) engine.pauseVideo()
    }

    /** F-VID-04: videos saved for later. */
    val watchLaterIds = viewingSession.observeWatchlist()
        .map { list -> list.map { it.videoId }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    /** F-VID-07: downloaded video ids, persisted in Room (DB v5). */
    val downloads = downloadedContent.observeByType("video")
        .map { list -> list.map { it.contentId }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    /** Download taps report their real outcome; the screen toasts only what happened. */
    private val _downloadOutcomes = MutableSharedFlow<com.example.onespace.domain.session.repository.DownloadOutcome>(extraBufferCapacity = 4)
    val downloadOutcomes = _downloadOutcomes.asSharedFlow()

    fun toggleDownload(videoId: String, title: String = "", subtitle: String = "") {
        viewModelScope.launch {
            if (videoId in downloads.value) {
                downloadedContent.remove(videoId)
                _downloadOutcomes.emit(com.example.onespace.domain.session.repository.DownloadOutcome(videoId, added = false, ok = true))
            } else {
                val ok = downloadedContent.add(videoId, "video", title, subtitle)
                _downloadOutcomes.emit(com.example.onespace.domain.session.repository.DownloadOutcome(videoId, added = true, ok = ok))
            }
        }
    }

    /** F-VID-10: recording the extraction makes the library entry real;
     *  only the first extraction of a video pays the bonus. */
    fun addExtracted(videoId: String, title: String, creator: String, url: String, duration: String) {
        viewModelScope.launch {
            val existing = extractedAudio.observeAll().first().any { it.videoId == videoId }
            extractedAudio.add(videoId, title, creator, url, duration)
            if (!existing) addPoints("extract_mp3", 5)
        }
    }

    /** Correct end-of-video quiz answers in a row; a wrong answer resets it. */
    private val _quizCombo = MutableStateFlow(0)
    val quizCombo = _quizCombo.asStateFlow()

    /** Quizzes answered this session; rotates the question type. */
    private val _quizRound = MutableStateFlow(0)
    val quizRound = _quizRound.asStateFlow()

    /**
     * F-VID-18: records an end-of-video quiz answer and returns the points it earned.
     * The reward grows with the combo (see QuizCombo).
     */
    fun answerQuiz(correct: Boolean): Int {
        val combo = QuizCombo.next(_quizCombo.value, correct)
        _quizCombo.value = combo
        _quizRound.value += 1
        val reward = if (correct) QuizCombo.reward(combo) else 0
        if (correct) {
            viewModelScope.launch {
                addPoints("quiz_cuoi_video", reward)
                submitScore(QUIZ_COMBO_RECORD_ID, combo)
            }
        }
        return reward
    }

    fun toggleWatchLater(videoId: String, title: String = "") {
        viewModelScope.launch {
            if (videoId in watchLaterIds.value) viewingSession.removeFromWatchlist(videoId)
            else viewingSession.addToWatchlist(videoId, title)
        }
    }

    fun retry() { refresh.value = refresh.value + 1 }

    /** The single shared video player instance (ADR-08: never recreated per screen). */
    val player: Player get() = engine.videoPlayer
}
