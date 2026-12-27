package com.echo.ktv

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import com.echo.ktv.api.SongItem
import com.echo.ktv.ui.MainTvScreen
import java.io.File
import java.time.Duration
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], qualifiers = "zh-rCN-w960dp-h540dp-land-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CinemaTest {
    @Test fun homeAndRemote() {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java)
        val activity = controller.get()
        activity.setTheme(R.style.Theme_KugoKTV)
        controller.setup().windowFocusChanged(true)
        activity.window.decorView.requestFocusFromTouch()
        val songs = listOf("晴天" to "周杰伦", "逆战" to "张杰", "十年" to "陈奕迅",
            "海阔天空" to "Beyond", "七里香" to "周杰伦").map {
            SongItem(it.first, it.second, "", "", 0)
        }
        val address = androidx.compose.runtime.mutableStateOf("192.0.2.28")
        activity.setContent { MaterialTheme { MainTvScreen(songs, address.value) } }
        val root = activity.window.decorView
        fun settle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(450))
        fun shot(name: String): Bitmap {
            settle()
            val bitmap = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
            root.draw(Canvas(bitmap))
            File(System.getProperty("cinema.screens", "build"), "$name.png").outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            return bitmap
        }
        fun key(code: Int) {
            activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code).apply { source = android.view.InputDevice.SOURCE_DPAD })
            activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code).apply { source = android.view.InputDevice.SOURCE_DPAD })
            settle()
        }
        settle()
        val start = shot("home")
        key(KeyEvent.KEYCODE_DPAD_UP)
        repeat(2) { key(KeyEvent.KEYCODE_DPAD_RIGHT) }
        key(KeyEvent.KEYCODE_DPAD_CENTER)
        val dialog = org.robolectric.shadows.ShadowDialog.getLatestDialog()
        assertTrue("QR dialog should open", dialog != null && dialog.isShowing)
        val window = dialog.window!!.decorView
        val composite = start.copy(Bitmap.Config.ARGB_8888, true)
        window.draw(Canvas(composite))
        File(System.getProperty("cinema.screens"), "tv-qr.png").outputStream().use {
            composite.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        address.value = "192.0.2.29"
        settle()
        val changed = Bitmap.createBitmap(window.width,window.height,Bitmap.Config.ARGB_8888)
        window.draw(Canvas(changed))
        File(System.getProperty("cinema.screens"), "qr-changed.png").outputStream().use {
            changed.compress(Bitmap.CompressFormat.PNG,100,it)
        }
        dialog.onBackPressed()
        settle()
        assertTrue("Back should dismiss QR dialog", !dialog.isShowing)
        key(KeyEvent.KEYCODE_DPAD_LEFT)
        key(KeyEvent.KEYCODE_DPAD_LEFT)
        key(KeyEvent.KEYCODE_DPAD_DOWN)
        key(KeyEvent.KEYCODE_DPAD_LEFT)
        key(KeyEvent.KEYCODE_DPAD_RIGHT)
        val singer = shot("right")
        assertTrue("Right should move focus", !start.sameAs(singer))
        key(KeyEvent.KEYCODE_DPAD_CENTER)
        val search = shot("search")
        assertTrue("Center should open singer search", !singer.sameAs(search))
        key(KeyEvent.KEYCODE_DPAD_CENTER)
        assertTrue("First keyboard key should type a letter", !search.sameAs(shot("typed")))
        activity.onBackPressedDispatcher.onBackPressed()
        val home = shot("back")
        assertTrue("Back should restore home", start.sameAs(home))
        key(KeyEvent.KEYCODE_DPAD_DOWN)
        key(KeyEvent.KEYCODE_DPAD_RIGHT)
        key(KeyEvent.KEYCODE_DPAD_CENTER)
        val category = shot("category")
        assertTrue("Category view should open", !category.sameAs(home))
        activity.onBackPressedDispatcher.onBackPressed()
        settle()
        key(KeyEvent.KEYCODE_DPAD_DOWN)
        key(KeyEvent.KEYCODE_DPAD_DOWN)
        val first = shot("first")
        repeat(4) { key(KeyEvent.KEYCODE_DPAD_RIGHT) }
        assertTrue("Song rail should scroll", !first.sameAs(shot("rail")))
        controller.pause().stop().destroy()
    }
}
