package nl.carroautomotive.launcher.phone

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.delay
import nl.carroautomotive.launcher.sound.SoundFx
import nl.carroautomotive.launcher.ui.components.Feedback
import nl.carroautomotive.launcher.ui.components.LocalFeedback
import nl.carroautomotive.launcher.ui.components.pressable
import nl.carroautomotive.launcher.ui.theme.Carro
import nl.carroautomotive.launcher.ui.theme.CarroColors
import nl.carroautomotive.launcher.ui.theme.CarroTheme

/**
 * Het Carro-belscherm als venster boven álle apps (ook boven de 'Call Active'-popup van Junsun).
 * Vereist de toestemming 'Weergeven boven andere apps'. Kan verkleind worden tot een balk bovenin.
 */
class CallOverlay(private val context: Context, private val sound: SoundFx) {

    private val wm = context.getSystemService(WindowManager::class.java)
    private var view: ComposeView? = null
    private var owner: Owner? = null
    private var minimized by androidx.compose.runtime.mutableStateOf(false)

    fun allowed(): Boolean = Settings.canDrawOverlays(context)

    val showing get() = view != null

    fun show() {
        if (view != null || !allowed()) return
        minimized = false
        val o = Owner().also { owner = it }
        val v = ComposeView(context).apply {
            setViewTreeLifecycleOwner(o)
            setViewTreeSavedStateRegistryOwner(o)
            setContent {
                CarroTheme {
                    CompositionLocalProvider(LocalFeedback provides Feedback { sound.play(it) }) { Content() }
                }
            }
        }
        o.start()
        runCatching { wm.addView(v, params(full = true)) }.onSuccess { view = v }.onFailure { o.stop() }
    }

    /** Niets te doen: het venster staat er al. (Vroeger werd de view hier steeds verwijderd/opnieuw
     *  toegevoegd, wat CPU verbrandde en meet-crashes gaf, terwijl een SYSTEM_ERROR-balk er toch boven ligt.) */
    fun raise() = Unit

    fun hide() {
        view?.let { v -> runCatching { wm.removeView(v) } }
        view = null
        owner?.stop(); owner = null
    }

    private fun minimize(min: Boolean) {
        // Alleen de inhoud wisselt (groot scherm ↔ balk bovenin); het venster blijft schermvullend.
        minimized = min
    }

    @Suppress("DEPRECATION")
    // Altijd een begrensd, schermvullend venster. De verkleinde balk tekenen we ín dat venster,
    // zodat de inhoud nooit met onbegrensde constraints wordt opgemeten (dat gaf de StackOverflow).
    private fun params(full: Boolean) = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
            WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
        PixelFormat.TRANSLUCENT,
    ).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL }

    @Composable
    private fun Content() {
        val calls by CallManager.calls.collectAsStateWithLifecycle()
        val audio by CallManager.audio.collectAsStateWithLifecycle()
        val call = calls.firstOrNull { it.state == CallUi.State.RINGING } ?: calls.firstOrNull() ?: return
        // Inkomend gesprek: altijd groot
        LaunchedEffect(call.state) { if (minimized && call.state == CallUi.State.RINGING) minimize(false) }
        if (minimized) {
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxWidth(), contentAlignment = androidx.compose.ui.Alignment.TopCenter) { Pill(call) }
        } else {
            InCall(call, calls.size, audio, actions, onMinimize = { minimize(true) })
        }
    }

    @Composable
    private fun Pill(call: CallUi) {
        var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
        LaunchedEffect(call.state) { while (call.state == CallUi.State.ACTIVE) { now = System.currentTimeMillis(); delay(500) } }
        Row(
            Modifier.clip(RoundedCornerShape(100.dp)).background(CarroColors.Surface)
                .pressable(sound = SoundFx.Kind.OPEN) { minimize(false) }.padding(start = 22.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(CarroColors.Success))
            Spacer(Modifier.width(12.dp))
            Text(call.title, style = Carro.type.label, color = CarroColors.Text, maxLines = 1)
            Spacer(Modifier.width(12.dp))
            if (call.connectedAt > 0) Text(CallClock.format((now - call.connectedAt).coerceAtLeast(0) / 1000), style = Carro.type.label, color = CarroColors.TextDim)
            Spacer(Modifier.width(14.dp))
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(CarroColors.redGradient).pressable(sound = SoundFx.Kind.OPEN) { CallManager.hangup(call.id) },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.CallEnd, "Ophangen", tint = Color.White, modifier = Modifier.size(22.dp)) }
        }
    }

    private val actions = object : PhoneActions {
        override fun close() = minimize(true)
        override fun call(number: String) = Unit
        override fun answer(id: Int) { CallManager.answer(id) }
        override fun reject(id: Int) { CallManager.reject(id) }
        override fun hangup(id: Int) { CallManager.hangup(id) }
        override fun hold(id: Int, on: Boolean) { CallManager.hold(id, on) }
        override fun dtmf(id: Int, digit: Char) { CallManager.dtmf(id, digit) }
        override fun setMuted(on: Boolean) { CallManager.setMuted(on) }
        override fun setViaPhone(on: Boolean) = CallManager.setViaPhone(on)
        override fun makeDefault() = Unit
        override fun grantPermissions() = Unit
        override fun pair() = Unit
        override fun openVendor(screen: PhoneActions.VendorScreen) = Unit
    }

    /** Minimale lifecycle voor een Compose-venster buiten een Activity. */
    private class Owner : LifecycleOwner, SavedStateRegistryOwner {
        private val registry = LifecycleRegistry(this)
        private val saved = SavedStateRegistryController.create(this)
        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry
        fun start() {
            saved.performRestore(null)
            registry.currentState = Lifecycle.State.RESUMED
        }
        fun stop() { registry.currentState = Lifecycle.State.DESTROYED }
    }
}
