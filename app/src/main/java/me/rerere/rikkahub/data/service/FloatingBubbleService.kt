package me.rerere.rikkahub.data.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Resources
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.BounceInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.target.ImageViewTarget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import me.rerere.rikkahub.R
import me.rerere.rikkahub.RouteActivity
import me.rerere.rikkahub.data.model.Avatar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * 悬浮球：主动消息到了，在屏幕上挂一个圆球，点一下进聊天页。
 */
class FloatingBubbleService : Service() {

    companion object {
        private const val TAG = "FloatingBubbleService"
        const val EXTRA_CONVERSATION_ID = "conversation_id"
        const val EXTRA_SENDER_NAME = "sender_name"
        const val EXTRA_AVATAR = "avatar_json"

        private const val BUBBLE_SIZE_DP = 56
        private const val RED_DOT_SIZE_DP = 14
        private const val CLICK_THRESHOLD_PX = 16f
        private const val MAX_ALIVE_MS = 60_000L
        private const val FOREGROUND_NOTIF_ID = 20014
        private const val CHANNEL_ID = "proactive_message"

        const val ACTION_DISMISS = "me.rerere.rikkahub.DISMISS_BUBBLE"

        fun show(context: Context, conversationId: String, senderName: String, avatar: Avatar) {
            val intent = Intent(context, FloatingBubbleService::class.java).apply {
                putExtra(EXTRA_CONVERSATION_ID, conversationId)
                putExtra(EXTRA_SENDER_NAME, senderName)
                putExtra(EXTRA_AVATAR, Json.encodeToString(Avatar.serializer(), avatar))
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun dismiss(context: Context) {
            runCatching {
                context.startService(
                    Intent(context, FloatingBubbleService::class.java).apply {
                        action = ACTION_DISMISS
                    }
                )
            }
        }
    }

    private lateinit var windowManager: WindowManager
    private var bubbleView: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var shakeAnimator: android.animation.ValueAnimator? = null
    private var popAnimator: android.animation.ObjectAnimator? = null

    private val autoDismissRunnable = Runnable {
        Log.d(TAG, "Auto dismiss after timeout")
        stopSelf()
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_DISMISS) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundCompat()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            Log.w(TAG, "No overlay permission, skip showing bubble")
            stopSelf()
            return START_NOT_STICKY
        }

        val conversationId = intent?.getStringExtra(EXTRA_CONVERSATION_ID)
        val senderName = intent?.getStringExtra(EXTRA_SENDER_NAME) ?: "AI"
        val avatarJson = intent?.getStringExtra(EXTRA_AVATAR)
        val avatar = try {
            avatarJson?.let { Json.decodeFromString(Avatar.serializer(), it) } ?: Avatar.Dummy
        } catch (e: Exception) {
            Log.w(TAG, "Failed to decode avatar, fallback to Dummy", e)
            Avatar.Dummy
        }

        if (conversationId == null) {
            Log.w(TAG, "No conversationId, skip")
            stopSelf()
            return START_NOT_STICKY
        }

        removeBubbleInternal()
        showBubble(conversationId, senderName, avatar)

        handler.removeCallbacks(autoDismissRunnable)
        handler.postDelayed(autoDismissRunnable, MAX_ALIVE_MS)

        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(autoDismissRunnable)
        stopAnimations()
        removeBubbleInternal()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        stopSelf()
    }

    private fun startForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        "主动消息",
                        NotificationManager.IMPORTANCE_LOW
                    )
                )
            }
        }
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("有一句话到门口了")
            .setSmallIcon(R.drawable.ic_stat_rikkahub)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                FOREGROUND_NOTIF_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(FOREGROUND_NOTIF_ID, notification)
        }
    }

    private fun showBubble(conversationId: String, senderName: String, avatar: Avatar) {
        val sizePx = dp(BUBBLE_SIZE_DP)
        val accentColor = resolveAccentColor()

        val container = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(sizePx, sizePx)
        }

        val bgDrawable = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(accentColor)
            setStroke(dp(2), Color.WHITE)
        }

        when (avatar) {
            is Avatar.Image -> {
                val imageView = ImageView(this).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    background = bgDrawable
                    clipToOutline = true
                    outlineProvider = object : android.view.ViewOutlineProvider() {
                        override fun getOutline(view: View, outline: android.graphics.Outline) {
                            outline.setOval(0, 0, view.width, view.height)
                        }
                    }
                }
                container.addView(imageView, FrameLayout.LayoutParams(sizePx, sizePx))
                loadAvatar(imageView, avatar.url, senderName, accentColor)
            }

            is Avatar.Emoji -> {
                val tv = TextView(this).apply {
                    text = avatar.content
                    textSize = 26f
                    setTextColor(Color.WHITE)
                    gravity = Gravity.CENTER
                    background = bgDrawable
                }
                container.addView(tv, FrameLayout.LayoutParams(sizePx, sizePx))
            }

            is Avatar.Dummy -> {
                val initial = senderName.firstOrNull()?.uppercaseChar()?.toString() ?: "A"
                val tv = TextView(this).apply {
                    text = initial
                    textSize = 26f
                    setTextColor(Color.WHITE)
                    gravity = Gravity.CENTER
                    background = bgDrawable
                }
                container.addView(tv, FrameLayout.LayoutParams(sizePx, sizePx))
            }
        }

        val redDotSize = dp(RED_DOT_SIZE_DP)
        val redDot = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#FF3B30"))
                setStroke(dp(2), Color.WHITE)
            }
        }
        val redDotLp =
            FrameLayout.LayoutParams(redDotSize, redDotSize, Gravity.END or Gravity.BOTTOM).apply {
                marginEnd = dp(2)
                bottomMargin = dp(2)
            }
        container.addView(redDot, redDotLp)

        container.elevation = dp(8).toFloat()

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = screenWidth() - sizePx - dp(12)
            y = screenHeight() / 3
        }

        setupTouchListener(container, params, conversationId)

        try {
            windowManager.addView(container, params)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to add bubble view", e)
            stopSelf()
            return
        }

        bubbleView = container
        layoutParams = params

        startAnimations(container)
    }

    private fun loadAvatar(
        imageView: ImageView,
        url: String,
        senderName: String,
        accentColor: Int,
    ) {
        scope.launch {
            runCatching {
                val loader = SingletonImageLoader.get(this@FloatingBubbleService)
                val request = ImageRequest.Builder(this@FloatingBubbleService)
                    .data(url)
                    .target(ImageViewTarget(imageView))
                    .build()
                loader.execute(request)
            }.onFailure {
                Log.w(TAG, "Failed to load avatar image, fallback to initial", it)
                imageView.setImageDrawable(null)
                val initial = senderName.firstOrNull()?.uppercaseChar()?.toString() ?: "A"
                imageView.setBackgroundColor(accentColor)
                val tv = TextView(this@FloatingBubbleService).apply {
                    text = initial
                    textSize = 26f
                    setTextColor(Color.WHITE)
                    gravity = Gravity.CENTER
                }
                (imageView.parent as? FrameLayout)?.addView(
                    tv,
                    FrameLayout.LayoutParams(dp(BUBBLE_SIZE_DP), dp(BUBBLE_SIZE_DP))
                )
            }
        }
    }

    private fun setupTouchListener(
        view: View,
        params: WindowManager.LayoutParams,
        conversationId: String,
    ) {
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var isDragging = false

        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    isDragging = false
                    stopAnimations()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - initialTouchX
                    val dy = event.rawY - initialTouchY
                    if (abs(dx) > CLICK_THRESHOLD_PX || abs(dy) > CLICK_THRESHOLD_PX) {
                        isDragging = true
                    }
                    params.x = initialX + dx.toInt()
                    params.y = initialY + dy.toInt()
                    runCatching { windowManager.updateViewLayout(view, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!isDragging) {
                        openConversation(conversationId)
                        stopSelf()
                    } else {
                        snapToEdge(view, params)
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun snapToEdge(view: View, params: WindowManager.LayoutParams) {
        val sizePx = dp(BUBBLE_SIZE_DP)
        val targetX = if (params.x + sizePx / 2 < screenWidth() / 2) {
            dp(12)
        } else {
            screenWidth() - sizePx - dp(12)
        }
        val from = params.x
        val animator = android.animation.ValueAnimator.ofInt(from, targetX).apply {
            duration = 200
            addUpdateListener {
                params.x = it.animatedValue as Int
                runCatching { windowManager.updateViewLayout(view, params) }
            }
        }
        animator.start()
        handler.postDelayed({ bubbleView?.let { startAnimations(it) } }, 220)
    }

    private fun openConversation(conversationId: String) {
        runCatching {
            val intent = Intent(this, RouteActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
                putExtra("conversationId", conversationId)
            }
            startActivity(intent)
        }.onFailure {
            Log.e(TAG, "Failed to open conversation", it)
        }
    }

    private fun startAnimations(view: View) {
        stopAnimations()
        popAnimator = android.animation.ObjectAnimator.ofPropertyValuesHolder(
            view,
            android.animation.PropertyValuesHolder.ofFloat("scaleX", 0.6f, 1.2f, 1f),
            android.animation.PropertyValuesHolder.ofFloat("scaleY", 0.6f, 1.2f, 1f),
        ).apply {
            duration = 350
            interpolator = BounceInterpolator()
            start()
        }
        handler.postDelayed({
            if (bubbleView == null) return@postDelayed
            shakeAnimator = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 600
                repeatMode = android.animation.ValueAnimator.RESTART
                repeatCount = android.animation.ValueAnimator.INFINITE
                addUpdateListener {
                    val phase = it.animatedValue as Float
                    val angle = (sin(phase * 2 * PI) * 8).toFloat()
                    view.rotation = angle
                }
                start()
            }
        }, 400)
    }

    private fun stopAnimations() {
        shakeAnimator?.cancel()
        shakeAnimator = null
        popAnimator?.cancel()
        popAnimator = null
        bubbleView?.rotation = 0f
    }

    private fun removeBubbleInternal() {
        bubbleView?.let { v ->
            runCatching { windowManager.removeView(v) }
        }
        bubbleView = null
        layoutParams = null
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            Resources.getSystem().displayMetrics
        ).toInt()

    private fun screenWidth(): Int = Resources.getSystem().displayMetrics.widthPixels
    private fun screenHeight(): Int = Resources.getSystem().displayMetrics.heightPixels

    private fun resolveAccentColor(): Int {
        return runCatching {
            val typedValue = TypedValue()
            theme.resolveAttribute(android.R.attr.colorAccent, typedValue, true)
            if (typedValue.resourceId != 0) {
                ContextCompat.getColor(this, typedValue.resourceId)
            } else {
                typedValue.data
            }
        }.getOrDefault(Color.parseColor("#FF8800"))
    }
}
