package com.explainer.app.overlay

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.util.DisplayMetrics
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.explainer.app.R
import com.explainer.app.ui.ExplainerTheme
import com.explainer.app.ui.MainViewModel
import com.explainer.app.ui.PanelContent
import com.explainer.app.ui.Screen

/**
 * Explainer floating window: a panel over all apps (not an activity).
 * Touches above the panel go to the app under it (YouTube keeps working);
 * the panel closes only with its ✕ button.
 */
class OverlayPanel(
    private val service: Service,
    private val wm: WindowManager,
    private val onClose: () -> Unit,
    private val onFullScreen: (entryId: String?, input: String?) -> Unit,
) {
    private val owner = OverlayOwner()
    private val vm: MainViewModel
    private val root: PanelRootLayout
    private val params: WindowManager.LayoutParams

    var isShown = false
        private set

    init {
        owner.start()
        vm = ViewModelProvider(
            owner,
            ViewModelProvider.AndroidViewModelFactory.getInstance(service.application),
        )[MainViewModel::class.java]

        val ctx = ContextThemeWrapper(service, R.style.Theme_Explainer)
        val compose = ComposeView(ctx).apply {
            setContent {
                // Система сдвигает окно поверх приложений вверх над клавиатурой только в режиме RESIZE.
                // Для верхнего поля клавиатура должна ложиться поверх панели, для поля чата — поднимать её.
                LaunchedEffect(vm.chatFocused) { setImeResize(vm.chatFocused) }
                ExplainerTheme(vm.strings) {
                    PanelContent(
                        vm = vm,
                        onClose = onClose,
                        onFullScreen = ::goFullScreen,
                        onResize = ::resizeBy,
                        onResizeEnd = ::saveHeight,
                    )
                }
            }
        }
        root = PanelRootLayout(
            ctx,
            onOutsideTouch = { setFocusable(false) },
            onInsideTouch = { setFocusable(true) },
            onBack = ::onBack,
        ).apply {
            addView(compose, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
        }

        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            targetHeight(PanelPrefs.heightFraction(service)),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            // NOT_TOUCH_MODAL — касания вне панели получает приложение под ней;
            // WATCH_OUTSIDE_TOUCH — узнаём о таком касании и отдаём клавиатуру/«Назад» тому приложению.
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
            applyImeFit(this, resize = false)
            windowAnimations = android.R.style.Animation_InputMethod
        }
    }

    fun show() {
        if (isShown) return
        setFocusable(true, apply = false)
        params.height = targetHeight(PanelPrefs.heightFraction(service))
        runCatching { wm.addView(root, params) }.onSuccess { isShown = true }
    }

    fun explain(text: String) = vm.startWith(text)

    fun restore(entryId: String?, input: String?) = vm.restore(entryId, input)

    fun goFullScreen() = onFullScreen(vm.current?.id, vm.input.takeIf { it.isNotBlank() })

    fun destroy() {
        if (isShown) runCatching { wm.removeView(root) }
        isShown = false
        owner.destroy()
    }

    fun onConfigurationChanged() {
        if (!isShown) return
        params.height = targetHeight(PanelPrefs.heightFraction(service))
        runCatching { wm.updateViewLayout(root, params) }
    }

    /** «Back» returns to the main screen of the panel; on it, the keyboard and «Back» go to the app below. */
    private fun onBack() {
        if (vm.screen == Screen.History || vm.screen == Screen.Settings) vm.navigate(Screen.Main) else setFocusable(false)
    }

    // ---------- высота ----------

    private fun resizeBy(dy: Float) {
        if (!isShown) return
        val h = screenHeight()
        params.height = (params.height - dy.toInt())
            .coerceIn((h * PanelPrefs.MIN_FRACTION).toInt(), (h * PanelPrefs.MAX_FRACTION).toInt())
        runCatching { wm.updateViewLayout(root, params) }
    }

    private fun saveHeight() {
        PanelPrefs.setHeightFraction(service, params.height / screenHeight().toFloat())
    }

    private fun targetHeight(fraction: Float) = (screenHeight() * fraction).toInt()

    @Suppress("DEPRECATION")
    private fun screenHeight(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val m = wm.currentWindowMetrics
            val bars = m.windowInsets.getInsetsIgnoringVisibility(
                android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout()
            )
            m.bounds.height() - bars.top - bars.bottom
        } else {
            val dm = DisplayMetrics()
            wm.defaultDisplay.getMetrics(dm)
            dm.heightPixels
        }

    // ---------- фокус (клавиатура и «Назад») ----------

    private fun setImeResize(resize: Boolean) {
        val mode = if (resize) WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        else WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
        if (params.softInputMode == mode) return
        params.softInputMode = mode
        applyImeFit(params, resize)
        if (isShown) runCatching { wm.updateViewLayout(root, params) }
    }

    /**
     * На Android 11+ положение окна задаётся через fitInsetsTypes: если в нём есть ime(),
     * окно с gravity=BOTTOM система поднимает над клавиатурой. Указываем явно — тогда
     * система не добавляет ime() сама (флаг FIT_INSETS_CONTROLLED ставится автоматически).
     */
    private fun applyImeFit(p: WindowManager.LayoutParams, resize: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val bars = android.view.WindowInsets.Type.systemBars()
        p.fitInsetsTypes = if (resize) bars or android.view.WindowInsets.Type.ime() else bars
    }

    private var focusable = true

    private fun setFocusable(value: Boolean, apply: Boolean = true) {
        if (focusable == value && apply) return
        focusable = value
        params.flags = if (value) {
            params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
        } else {
            params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        }
        if (apply && isShown) runCatching { wm.updateViewLayout(root, params) }
    }
}

/** Корневой контейнер окна: ловит касания вне панели и кнопку «Назад». */
@SuppressLint("ViewConstructor")
private class PanelRootLayout(
    context: Context,
    private val onOutsideTouch: () -> Unit,
    private val onInsideTouch: () -> Unit,
    private val onBack: () -> Unit,
) : FrameLayout(context) {

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_OUTSIDE -> {
                onOutsideTouch()
                return false
            }
            MotionEvent.ACTION_DOWN -> onInsideTouch()
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK) {
            if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) onBack()
            return true
        }
        return super.dispatchKeyEvent(event)
    }
}

/** Жизненный цикл для Compose в окне без activity. */
private class OverlayOwner : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
    private val registry = LifecycleRegistry(this)
    private val savedState = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry
    override val viewModelStore = ViewModelStore()

    fun start() {
        savedState.performAttach()
        savedState.performRestore(null)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun destroy() {
        registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        viewModelStore.clear()
    }
}
