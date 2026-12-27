package com.echo.ktv

import android.os.Looper
import android.view.InputDevice
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import com.echo.ktv.api.MvItem
import com.echo.ktv.playback.KtvPlayerManager
import com.echo.ktv.playback.PlayableItem
import com.echo.ktv.ui.VideoPlayerOverlay
import java.time.Duration
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], qualifiers = "zh-rCN-w960dp-h540dp-land-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SurfaceCinemaTest {
    @Test fun mediaViewDoesNotConsumeRemote() {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java)
        val activity = controller.get()
        activity.setTheme(R.style.Theme_KugoKTV)
        controller.setup().windowFocusChanged(true)
        activity.window.decorView.requestFocusFromTouch()
        KtvPlayerManager.initialize(activity)
        val player = checkNotNull(KtvPlayerManager.getPlayer())
        val mv = PlayableItem.Mv(MvItem("模拟画面","酷唱","",240,""), "")
        var closed = 0
        activity.setContent { MaterialTheme { VideoPlayerOverlay(mv) { closed++ } } }
        fun idle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(180))
        fun key(code:Int) {
            for(action in listOf(KeyEvent.ACTION_DOWN,KeyEvent.ACTION_UP)) {
                activity.dispatchKeyEvent(KeyEvent(action,code).apply { source = InputDevice.SOURCE_DPAD })
            }
            idle()
        }
        idle()
        repeat(3) { key(KeyEvent.KEYCODE_DPAD_RIGHT) }
        key(KeyEvent.KEYCODE_DPAD_CENTER)
        val dialog = ShadowDialog.getLatestDialog()
        assertTrue("PlayerView did not swallow arrows or OK",dialog!=null && dialog.isShowing)
        assertFalse("OK on tuning must not start playback",player.playWhenReady)
        dialog.onBackPressed()
        idle()
        repeat(2) { key(KeyEvent.KEYCODE_DPAD_RIGHT) }
        key(KeyEvent.KEYCODE_DPAD_CENTER)
        key(KeyEvent.KEYCODE_DPAD_LEFT)
        assertEquals(.95f,player.volume,.001f)
        key(KeyEvent.KEYCODE_BACK)
        assertEquals(0,closed)
        key(KeyEvent.KEYCODE_BACK)
        assertEquals(1,closed)
        assertEquals(0,player.mediaItemCount)
        controller.pause().stop().destroy()
        KtvPlayerManager.release()
        idle()
    }
}
