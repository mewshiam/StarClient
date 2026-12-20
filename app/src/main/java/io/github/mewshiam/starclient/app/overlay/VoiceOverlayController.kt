package io.github.mewshiam.starclient.app.overlay

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import io.github.mewshiam.starclient.app.R
import io.github.mewshiam.starclient.app.service.MicrophoneMode
import io.github.mewshiam.starclient.app.service.TeamSpeakServiceState
import io.github.mewshiam.starclient.audio.opus.AudioRouteKind
import io.github.mewshiam.starclient.protocol.parseChannelSpacer
import kotlin.math.abs
import kotlin.math.roundToInt

internal class VoiceOverlayController(
    context: Context,
    private val callbacks: Callbacks,
) {
    interface Callbacks {
        fun onPushToTalkChanged(pressed: Boolean)
        fun onToggleMicMute()
        fun onToggleDeafen()
        fun onCycleAudioRoute()
        fun onDisconnect()
        fun onOpenApp()
        fun onDismissOverlay()
    }

    private val appContext = context.applicationContext
    private val windowManager = appContext.getSystemService(WindowManager::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val touchSlop = ViewConfiguration.get(appContext).scaledTouchSlop

    private var mainView: FrameLayout? = null
    private var mainParams: WindowManager.LayoutParams? = null
    private var dismissView: FrameLayout? = null
    private var dismissParams: WindowManager.LayoutParams? = null
    private var dismissBadge: TextView? = null
    private var snapAnimator: ValueAnimator? = null

    private var isShowing = false
    private var isExpanded = false
    private var isDraggingBubble = false
    private var isBubbleTouchActive = false
    private var isPttHeldFromOverlay = false
    private var isRendering = false
    private var renderScheduled = false
    private var forceNextRender = false
    private var lastRenderKey: OverlayRenderKey? = null
    private var lastState: TeamSpeakServiceState = TeamSpeakServiceState()
    private var showPttButton = true
    private var overlayOpacity = 0.92f
    private var lastBubbleX: Int = dp(12)
    private var lastBubbleY: Int = dp(160)

    fun update(
        shouldShow: Boolean,
        state: TeamSpeakServiceState,
        showPttButton: Boolean,
        opacity: Float,
    ) {
        mainHandler.post {
            lastState = state
            this.showPttButton = showPttButton
            this.overlayOpacity = opacity.coerceIn(0.45f, 1.0f)

            if (!shouldShow || !canDrawOverlays(appContext)) {
                hideInternal()
                return@post
            }

            if (!isShowing) {
                showInternal()
            }
            scheduleRender(force = false)
        }
    }

    private fun scheduleRender(force: Boolean = false) {
        if (force) {
            forceNextRender = true
        }
        if (renderScheduled) return
        renderScheduled = true
        mainHandler.post {
            renderScheduled = false
            val forced = forceNextRender
            forceNextRender = false
            if (isShowing && !isDraggingBubble && !isBubbleTouchActive && !isPttHeldFromOverlay) {
                renderState(forced)
            }
        }
    }

    fun destroy() {
        mainHandler.post {
            hideInternal()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showInternal() {
        if (isShowing) return
        val type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        val (screenW, screenH) = screenDimensions()
        val initialPos = clampWindowPosition(
            x = lastBubbleX,
            y = lastBubbleY,
            viewWidthPx = dp(64),
            viewHeightPx = dp(64),
            screenWidthPx = screenW,
            screenHeightPx = screenH,
            minX = dp(8),
            minY = dp(32),
            bottomMarginPx = dp(48),
        )
        lastBubbleX = initialPos.first
        lastBubbleY = initialPos.second

        val container = FrameLayout(appContext)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = lastBubbleX
            y = lastBubbleY
        }

        val dismissRoot = FrameLayout(appContext).apply {
            visibility = View.GONE
        }
        val badge = TextView(appContext).apply {
            text = "×"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = circleDrawable(color = Color.argb(210, 32, 36, 44), strokeColor = Color.argb(180, 255, 255, 255), strokePx = dp(1))
        }
        dismissRoot.addView(badge, FrameLayout.LayoutParams(dp(56), dp(56), Gravity.CENTER))
        val dParams = WindowManager.LayoutParams(
            dp(64),
            dp(64),
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(40)
        }

        val addedDismiss = runCatching { windowManager.addView(dismissRoot, dParams) }.isSuccess
        val addedMain = runCatching { windowManager.addView(container, params) }.isSuccess
        if (!addedMain) {
            if (addedDismiss) runCatching { windowManager.removeViewImmediate(dismissRoot) }
            return
        }

        mainView = container
        mainParams = params
        dismissView = if (addedDismiss) dismissRoot else null
        dismissParams = if (addedDismiss) dParams else null
        dismissBadge = badge
        isShowing = true
        isExpanded = false
    }

    private fun hideInternal() {
        releasePttIfHeld()
        snapAnimator?.cancel()
        snapAnimator = null
        mainView?.let { v ->
            runCatching { windowManager.removeViewImmediate(v) }
        }
        dismissView?.let { v ->
            runCatching { windowManager.removeViewImmediate(v) }
        }
        mainView = null
        mainParams = null
        dismissView = null
        dismissParams = null
        dismissBadge = null
        isDraggingBubble = false
        isBubbleTouchActive = false
        renderScheduled = false
        forceNextRender = false
        lastRenderKey = null
        isShowing = false
        isExpanded = false
    }

    private fun releasePttIfHeld() {
        if (isPttHeldFromOverlay) {
            isPttHeldFromOverlay = false
            callbacks.onPushToTalkChanged(false)
        }
    }

    private fun renderState(force: Boolean = false) {
        if (isRendering || !isShowing) return
        val container = mainView ?: return
        val params = mainParams ?: return

        val state = lastState
        val participants = selectOverlayParticipants(
            snapshot = state.snapshot,
            activeSpeakerIds = state.activeSpeakerIds,
            isSelfSpeaking = state.isSelfSpeaking,
        )
        val alphaByte = overlayAlphaByte(overlayOpacity)
        val currentChannel = state.snapshot.channels.firstOrNull { it.id == state.snapshot.currentChannelId }
        val channelTitle = currentChannel?.let {
            parseChannelSpacer(it.name)?.text?.ifBlank { it.name } ?: it.name
        } ?: state.displayServerName.ifBlank { appContext.getString(R.string.app_name) }
        val activeRoute = state.audioRouting.selectedRoute
        val renderKey = buildOverlayRenderKey(
            isExpanded = isExpanded,
            channelTitle = channelTitle,
            pingMs = state.diagnostics.pingMs,
            participants = participants,
            microphoneMode = state.microphoneMode,
            playbackMuted = state.playbackMuted,
            isSelfSpeaking = state.isSelfSpeaking,
            audioRouteId = activeRoute.id,
            audioRouteKind = activeRoute.kind,
            audioRouteLabel = activeRoute.label,
            showPttButton = showPttButton,
            alphaByte = alphaByte,
        )
        if (!force && renderKey == lastRenderKey && container.childCount > 0) {
            return
        }

        isRendering = true
        try {
            lastRenderKey = renderKey
            container.removeAllViews()

            if (isExpanded) {
                releasePttIfHeld()
                dismissView?.visibility = View.GONE
                container.addView(buildExpandedCard(state, channelTitle, participants, alphaByte))
                val (screenW, screenH) = screenDimensions()
                val cardW = dp(276).coerceAtMost((screenW * 0.88f).roundToInt())
                val estCardH = dp(280)
                val clamped = clampWindowPosition(
                    x = params.x,
                    y = params.y,
                    viewWidthPx = cardW,
                    viewHeightPx = estCardH,
                    screenWidthPx = screenW,
                    screenHeightPx = screenH,
                    minX = dp(8),
                    minY = dp(32),
                    bottomMarginPx = dp(24),
                )
                params.x = clamped.first
                params.y = clamped.second
                if (container.isAttachedToWindow) {
                    runCatching { windowManager.updateViewLayout(container, params) }
                }
            } else {
                val bubble = buildCollapsedBubble(state, participants, alphaByte)
                container.addView(bubble)
                if (container.isAttachedToWindow) {
                    runCatching { windowManager.updateViewLayout(container, params) }
                }
            }
        } finally {
            isRendering = false
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildCollapsedBubble(
        state: TeamSpeakServiceState,
        participants: List<OverlayParticipantItem>,
        alphaByte: Int,
    ): View {
        val speakerSummary = formatOverlaySpeakerSummary(participants)
        val anyoneSpeaking = speakerSummary != null
        val isMuted = state.microphoneMode == MicrophoneMode.OFF
        val ringColor = when {
            anyoneSpeaking -> COLOR_VOICE_ACTIVE
            state.playbackMuted || isMuted -> COLOR_AMBER
            else -> COLOR_TS_BLUE
        }

        val root = LinearLayout(appContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val pill = LinearLayout(appContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(4), if (anyoneSpeaking || isMuted || state.playbackMuted) dp(10) else dp(4), dp(4))
            background = pillDrawable(
                fillColor = Color.argb(alphaByte, 24, 28, 36),
                strokeColor = if (anyoneSpeaking) ringColor else Color.argb(140, 255, 255, 255),
                strokePx = if (anyoneSpeaking) dp(2) else dp(1),
                radiusPx = dp(28),
            )
        }

        val avatarBox = FrameLayout(appContext).apply {
            background = circleDrawable(
                color = if (anyoneSpeaking) Color.argb(240, 22, 68, 44) else Color.argb(240, 38, 44, 56),
                strokeColor = ringColor,
                strokePx = dp(2),
            )
        }
        val iconView = ImageView(appContext).apply {
            setImageResource(R.drawable.ic_starclient_mark)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        avatarBox.addView(iconView, FrameLayout.LayoutParams(dp(44), dp(44)))
        pill.addView(avatarBox, LinearLayout.LayoutParams(dp(44), dp(44)))

        if (anyoneSpeaking) {
            val speakerTv = TextView(appContext).apply {
                text = speakerSummary
                setTextColor(COLOR_VOICE_ACTIVE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                typeface = Typeface.DEFAULT_BOLD
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                maxWidth = dp(128)
                setPadding(dp(8), 0, 0, 0)
            }
            pill.addView(speakerTv)
        } else if (state.playbackMuted || isMuted) {
            val badgeTv = TextView(appContext).apply {
                text = if (state.playbackMuted) {
                    appContext.getString(R.string.overlay_deafened_short)
                } else {
                    appContext.getString(R.string.overlay_muted_short)
                }
                setTextColor(COLOR_AMBER)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                typeface = Typeface.DEFAULT_BOLD
                maxLines = 1
                setPadding(dp(6), 0, 0, 0)
            }
            pill.addView(badgeTv)
        }

        attachBubbleDragHandler(pill)
        root.addView(pill)

        if (showPttButton && state.microphoneMode == MicrophoneMode.PUSH_TO_TALK) {
            val pttView = buildFloatingPttChip(state.isSelfSpeaking || isPttHeldFromOverlay, alphaByte)
            val lp = LinearLayout.LayoutParams(dp(44), dp(44)).apply {
                marginStart = dp(6)
            }
            root.addView(pttView, lp)
        }

        return root
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildFloatingPttChip(active: Boolean, alphaByte: Int): View {
        val btn = TextView(appContext).apply {
            text = appContext.getString(R.string.mic_mode_ptt)
            setTextColor(if (active) Color.BLACK else Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = circleDrawable(
                color = if (active) COLOR_VOICE_ACTIVE else Color.argb(alphaByte, 38, 44, 56),
                strokeColor = if (active) COLOR_VOICE_ACTIVE else COLOR_TS_BLUE,
                strokePx = dp(2),
            )
            setOnTouchListener { v, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                        isPttHeldFromOverlay = true
                        setTextColor(Color.BLACK)
                        background = circleDrawable(
                            color = COLOR_VOICE_ACTIVE,
                            strokeColor = COLOR_VOICE_ACTIVE,
                            strokePx = dp(2),
                        )
                        callbacks.onPushToTalkChanged(true)
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        if (isPttHeldFromOverlay) {
                            isPttHeldFromOverlay = false
                            callbacks.onPushToTalkChanged(false)
                            scheduleRender(force = true)
                        }
                        true
                    }
                    else -> true
                }
            }
        }
        return btn
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachBubbleDragHandler(target: View) {
        var downRawX = 0f
        var downRawY = 0f
        var startParamX = 0
        var startParamY = 0
        var dragging = false

        target.setOnTouchListener { _, event ->
            val container = mainView ?: return@setOnTouchListener false
            val params = mainParams ?: return@setOnTouchListener false
            val (screenW, screenH) = screenDimensions()

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    isBubbleTouchActive = true
                    snapAnimator?.cancel()
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startParamX = params.x
                    startParamY = params.y
                    dragging = false
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downRawX).roundToInt()
                    val dy = (event.rawY - downRawY).roundToInt()
                    if (!dragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                        dragging = true
                        isDraggingBubble = true
                        dismissView?.visibility = View.VISIBLE
                    }
                    if (dragging) {
                        val w = container.width.coerceAtLeast(dp(52))
                        val h = container.height.coerceAtLeast(dp(52))
                        val clamped = clampWindowPosition(
                            x = startParamX + dx,
                            y = startParamY + dy,
                            viewWidthPx = w,
                            viewHeightPx = h,
                            screenWidthPx = screenW,
                            screenHeightPx = screenH,
                            minX = 0,
                            minY = dp(24),
                            bottomMarginPx = 0,
                        )
                        params.x = clamped.first
                        params.y = clamped.second
                        if (container.isAttachedToWindow) {
                            runCatching { windowManager.updateViewLayout(container, params) }
                        }

                        val insideDismiss = isOverDismissZone(params, container, screenW, screenH)
                        updateDismissBadgeHighlight(insideDismiss)
                    }
                    true
                }

                MotionEvent.ACTION_UP -> {
                    isBubbleTouchActive = false
                    isDraggingBubble = false
                    dismissView?.visibility = View.GONE
                    updateDismissBadgeHighlight(false)
                    if (!dragging) {
                        lastBubbleX = params.x
                        lastBubbleY = params.y
                        isExpanded = true
                        scheduleRender(force = true)
                    } else if (isOverDismissZone(params, container, screenW, screenH)) {
                        callbacks.onDismissOverlay()
                    } else {
                        val w = container.width.coerceAtLeast(dp(52))
                        val targetX = snapToHorizontalEdge(params.x, w, screenW, dp(10))
                        lastBubbleY = params.y
                        animateSnapX(container, params, params.x, targetX)
                        scheduleRender(force = true)
                    }
                    true
                }

                MotionEvent.ACTION_CANCEL -> {
                    isBubbleTouchActive = false
                    val wasDragging = dragging
                    dragging = false
                    isDraggingBubble = false
                    dismissView?.visibility = View.GONE
                    updateDismissBadgeHighlight(false)
                    if (wasDragging) {
                        val w = container.width.coerceAtLeast(dp(52))
                        val targetX = snapToHorizontalEdge(params.x, w, screenW, dp(10))
                        lastBubbleY = params.y
                        animateSnapX(container, params, params.x, targetX)
                    }
                    scheduleRender(force = false)
                    true
                }

                else -> false
            }
        }
    }

    private fun isOverDismissZone(
        params: WindowManager.LayoutParams,
        container: View,
        screenW: Int,
        screenH: Int,
    ): Boolean {
        val bubbleCenterX = params.x + container.width / 2f
        val bubbleCenterY = params.y + container.height / 2f
        val targetCenterX = screenW / 2f
        val targetCenterY = screenH - dp(40) - dp(32).toFloat()
        return isInDismissZone(
            bubbleCenterX = bubbleCenterX,
            bubbleCenterY = bubbleCenterY,
            targetCenterX = targetCenterX,
            targetCenterY = targetCenterY,
            hitRadiusPx = dp(64).toFloat(),
        )
    }

    private fun updateDismissBadgeHighlight(active: Boolean) {
        val badge = dismissBadge ?: return
        badge.background = circleDrawable(
            color = if (active) Color.argb(235, 229, 57, 53) else Color.argb(210, 32, 36, 44),
            strokeColor = if (active) Color.WHITE else Color.argb(180, 255, 255, 255),
            strokePx = if (active) dp(2) else dp(1),
        )
        badge.scaleX = if (active) 1.15f else 1.0f
        badge.scaleY = if (active) 1.15f else 1.0f
    }

    private fun animateSnapX(
        container: View,
        params: WindowManager.LayoutParams,
        fromX: Int,
        toX: Int,
    ) {
        snapAnimator?.cancel()
        if (fromX == toX) {
            lastBubbleX = toX
            return
        }
        snapAnimator = ValueAnimator.ofInt(fromX, toX).apply {
            duration = 160L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                val cur = anim.animatedValue as Int
                params.x = cur
                lastBubbleX = cur
                if (container.isAttachedToWindow) {
                    runCatching { windowManager.updateViewLayout(container, params) }
                }
            }
            start()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildExpandedCard(
        state: TeamSpeakServiceState,
        channelTitle: String,
        participants: List<OverlayParticipantItem>,
        alphaByte: Int,
    ): View {
        val (screenW, _) = screenDimensions()
        val cardWidth = dp(276).coerceAtMost((screenW * 0.88f).roundToInt())

        val card = LinearLayout(appContext).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(12))
            background = pillDrawable(
                fillColor = Color.argb(alphaByte, 26, 30, 38),
                strokeColor = Color.argb(160, 77, 141, 255),
                strokePx = dp(1),
                radiusPx = dp(16),
            )
            layoutParams = FrameLayout.LayoutParams(cardWidth, FrameLayout.LayoutParams.WRAP_CONTENT)
        }

        // Header
        val header = LinearLayout(appContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(8))
        }
        val titleCol = LinearLayout(appContext).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleCol.addView(
            TextView(appContext).apply {
                text = channelTitle
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                typeface = Typeface.DEFAULT_BOLD
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            },
        )
        val pingMs = state.diagnostics.pingMs
        val subText = if (pingMs >= 0) {
            appContext.getString(R.string.ping_ms, pingMs) + " · " +
                appContext.getString(R.string.online_count, participants.size)
        } else {
            appContext.getString(R.string.online_count, participants.size)
        }
        titleCol.addView(
            TextView(appContext).apply {
                text = subText
                setTextColor(if (pingMs in 0..80) COLOR_VOICE_ACTIVE else Color.argb(200, 190, 200, 215))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                maxLines = 1
            },
        )
        header.addView(titleCol)

        header.addView(
            smallActionChip(appContext.getString(R.string.overlay_open_app), Color.argb(180, 44, 50, 64)) {
                isExpanded = false
                callbacks.onOpenApp()
            },
        )
        header.addView(
            smallActionChip("×", Color.argb(180, 44, 50, 64), marginStartPx = dp(6)) {
                callbacks.onDismissOverlay()
            },
        )
        header.addView(
            smallActionChip("−", Color.argb(200, 56, 64, 82), marginStartPx = dp(6)) {
                isExpanded = false
                val params = mainParams
                if (params != null) {
                    params.x = lastBubbleX
                    params.y = lastBubbleY
                }
                scheduleRender(force = true)
            },
        )
        card.addView(header)

        // Participants in current channel
        val scroll = ScrollView(appContext).apply {
            isVerticalScrollBarEnabled = true
        }
        val listCol = LinearLayout(appContext).apply {
            orientation = LinearLayout.VERTICAL
        }
        if (participants.isEmpty()) {
            listCol.addView(
                TextView(appContext).apply {
                    text = appContext.getString(R.string.channels_empty)
                    setTextColor(Color.argb(170, 200, 206, 216))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    setPadding(dp(4), dp(6), dp(4), dp(6))
                },
            )
        } else {
            participants.forEach { item ->
                listCol.addView(buildParticipantRow(item))
            }
        }
        scroll.addView(listCol)
        val listHeightLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            if (participants.size > 4) dp(156) else LinearLayout.LayoutParams.WRAP_CONTENT,
        )
        card.addView(scroll, listHeightLp)

        // Voice controls row
        val controls = LinearLayout(appContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, 0)
        }

        if (state.microphoneMode == MicrophoneMode.PUSH_TO_TALK) {
            val active = state.isSelfSpeaking || isPttHeldFromOverlay
            val pttBtn = TextView(appContext).apply {
                text = appContext.getString(if (active) R.string.ptt_transmitting else R.string.ptt_hold_to_talk)
                setTextColor(if (active) Color.BLACK else Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(10), dp(8), dp(10), dp(8))
                background = pillDrawable(
                    fillColor = if (active) COLOR_VOICE_ACTIVE else Color.argb(220, 44, 52, 68),
                    strokeColor = if (active) COLOR_VOICE_ACTIVE else COLOR_TS_BLUE,
                    strokePx = dp(1),
                    radiusPx = dp(10),
                )
                setOnTouchListener { _, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            isPttHeldFromOverlay = true
                            text = appContext.getString(R.string.ptt_transmitting)
                            setTextColor(Color.BLACK)
                            background = pillDrawable(
                                fillColor = COLOR_VOICE_ACTIVE,
                                strokeColor = COLOR_VOICE_ACTIVE,
                                strokePx = dp(1),
                                radiusPx = dp(10),
                            )
                            callbacks.onPushToTalkChanged(true)
                            true
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            if (isPttHeldFromOverlay) {
                                isPttHeldFromOverlay = false
                                callbacks.onPushToTalkChanged(false)
                                scheduleRender(force = true)
                            }
                            true
                        }
                        else -> true
                    }
                }
            }
            controls.addView(pttBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        } else {
            val muted = state.microphoneMode == MicrophoneMode.OFF
            val micLabel = appContext.getString(
                if (muted) R.string.notification_unmute_mic else R.string.notification_mute_mic,
            )
            val micBtn = actionButton(
                label = micLabel,
                bgColor = if (muted) Color.argb(210, 120, 50, 50) else Color.argb(220, 44, 52, 68),
                textColor = if (muted) Color.argb(255, 255, 205, 210) else Color.WHITE,
            ) { callbacks.onToggleMicMute() }
            controls.addView(micBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }

        val deafened = state.playbackMuted
        val deafBtn = actionButton(
            label = appContext.getString(if (deafened) R.string.notification_undeafen else R.string.audio_deafen),
            bgColor = if (deafened) Color.argb(210, 120, 82, 24) else Color.argb(220, 44, 52, 68),
            textColor = if (deafened) Color.argb(255, 255, 224, 178) else Color.WHITE,
        ) { callbacks.onToggleDeafen() }
        val deafLp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = dp(6)
        }
        controls.addView(deafBtn, deafLp)

        card.addView(controls)

        // Second row: Audio Route + Disconnect
        val bottomRow = LinearLayout(appContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6), 0, 0)
        }
        val activeRoute = state.audioRouting.selectedRoute
        val routeLabel = when (activeRoute.kind) {
            AudioRouteKind.SYSTEM -> appContext.getString(R.string.audio_route_system)
            AudioRouteKind.SPEAKER -> appContext.getString(R.string.audio_route_speaker)
            AudioRouteKind.EARPIECE -> appContext.getString(R.string.audio_route_earpiece)
            AudioRouteKind.BLUETOOTH -> activeRoute.label.ifBlank { appContext.getString(R.string.audio_route_bluetooth) }
            AudioRouteKind.WIRED -> activeRoute.label.ifBlank { appContext.getString(R.string.audio_route_wired) }
            AudioRouteKind.USB -> activeRoute.label.ifBlank { appContext.getString(R.string.audio_route_usb) }
            AudioRouteKind.OTHER -> activeRoute.label.ifBlank { appContext.getString(R.string.audio_route_label) }
        }
        val routeBtn = actionButton(
            label = routeLabel,
            bgColor = Color.argb(210, 40, 46, 60),
            textColor = COLOR_TS_BLUE,
        ) { callbacks.onCycleAudioRoute() }
        bottomRow.addView(routeBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.3f))

        val disconnectBtn = actionButton(
            label = appContext.getString(R.string.action_disconnect),
            bgColor = Color.argb(220, 168, 42, 42),
            textColor = Color.WHITE,
        ) { callbacks.onDisconnect() }
        val discLp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = dp(6)
        }
        bottomRow.addView(disconnectBtn, discLp)

        card.addView(bottomRow)
        return card
    }

    private fun buildParticipantRow(item: OverlayParticipantItem): View {
        val p = item.participant
        val row = LinearLayout(appContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), dp(4), dp(6), dp(4))
            if (item.isSpeaking) {
                background = pillDrawable(
                    fillColor = Color.argb(90, 35, 165, 90),
                    strokeColor = COLOR_VOICE_ACTIVE,
                    strokePx = dp(1),
                    radiusPx = dp(8),
                )
            }
        }

        val initial = p.nickname.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
        val ringColor = when {
            item.isSpeaking -> COLOR_VOICE_ACTIVE
            p.isAway -> COLOR_AMBER
            p.isInputMuted -> Color.argb(180, 239, 83, 80)
            else -> Color.argb(100, 255, 255, 255)
        }
        val avatar = TextView(appContext).apply {
            text = initial
            setTextColor(if (item.isSpeaking) COLOR_VOICE_ACTIVE else Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = circleDrawable(
                color = Color.argb(220, 42, 48, 60),
                strokeColor = ringColor,
                strokePx = if (item.isSpeaking) dp(2) else dp(1),
            )
        }
        row.addView(avatar, LinearLayout.LayoutParams(dp(26), dp(26)))

        val nick = TextView(appContext).apply {
            text = if (item.isOwn) "${p.nickname} (${appContext.getString(R.string.participant_you)})" else p.nickname
            setTextColor(if (item.isSpeaking) COLOR_VOICE_ACTIVE else Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = if (item.isSpeaking || item.isOwn) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(8), 0, dp(4), 0)
        }
        row.addView(nick, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        if (p.isInputMuted || p.isOutputMuted) {
            val status = TextView(appContext).apply {
                text = if (p.isOutputMuted) {
                    appContext.getString(R.string.overlay_deafened_short)
                } else {
                    appContext.getString(R.string.overlay_muted_short)
                }
                setTextColor(COLOR_AMBER)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                typeface = Typeface.DEFAULT_BOLD
            }
            row.addView(status)
        }
        return row
    }

    private fun actionButton(
        label: String,
        bgColor: Int,
        textColor: Int,
        onClick: () -> Unit,
    ): TextView = TextView(appContext).apply {
        text = label
        setTextColor(textColor)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        setPadding(dp(10), dp(8), dp(10), dp(8))
        background = pillDrawable(fillColor = bgColor, strokeColor = Color.TRANSPARENT, strokePx = 0, radiusPx = dp(10))
        setOnClickListener { onClick() }
    }

    private fun smallActionChip(
        label: String,
        bgColor: Int,
        marginStartPx: Int = 0,
        onClick: () -> Unit,
    ): TextView = TextView(appContext).apply {
        text = label
        setTextColor(Color.WHITE)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        setPadding(dp(8), dp(4), dp(8), dp(4))
        background = pillDrawable(fillColor = bgColor, strokeColor = Color.TRANSPARENT, strokePx = 0, radiusPx = dp(8))
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { marginStart = marginStartPx }
        setOnClickListener { onClick() }
    }

    private fun screenDimensions(): Pair<Int, Int> {
        val metricsBounds = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                val bounds = windowManager.currentWindowMetrics.bounds
                bounds.width() to bounds.height()
            }.getOrNull()
        } else {
            null
        }
        if (metricsBounds != null && metricsBounds.first > 0 && metricsBounds.second > 0) {
            return metricsBounds
        }
        val metrics = appContext.resources.displayMetrics
        return metrics.widthPixels to metrics.heightPixels
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            appContext.resources.displayMetrics,
        ).roundToInt()

    private fun circleDrawable(color: Int, strokeColor: Int, strokePx: Int): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
            if (strokePx > 0) setStroke(strokePx, strokeColor)
        }

    private fun pillDrawable(
        fillColor: Int,
        strokeColor: Int,
        strokePx: Int,
        radiusPx: Int,
    ): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = radiusPx.toFloat()
        setColor(fillColor)
        if (strokePx > 0) setStroke(strokePx, strokeColor)
    }

    companion object {
        private val COLOR_VOICE_ACTIVE = Color.rgb(35, 165, 90)
        private val COLOR_TS_BLUE = Color.rgb(77, 141, 255)
        private val COLOR_AMBER = Color.rgb(245, 158, 11)

        fun canDrawOverlays(context: Context): Boolean = Settings.canDrawOverlays(context)
    }
}
