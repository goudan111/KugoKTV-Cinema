package com.echo.ktv

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.KeyEvent.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.echo.ktv.ui.*
import com.echo.ktv.playback.KtvPlayerManager
import java.io.File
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
class RemoteCinemaTest {
    @Test fun navigationTimerAndDialogs() {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java)
        val activity = controller.get()
        activity.setTheme(R.style.Theme_KugoKTV)
        controller.setup().windowFocusChanged(true)
        val root = activity.window.decorView
        root.requestFocusFromTouch()
        var playing by mutableStateOf(true)
        var favorite by mutableStateOf(false)
        var vocal by mutableStateOf(false)
        var position by mutableStateOf(62000L)
        var volume by mutableStateOf(.75f)
        var closed = 0
        val commands = mutableListOf<Transport>()
        activity.setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize()) {
                    Image(painterResource(R.drawable.stage), null, Modifier.fillMaxSize(), contentScale=ContentScale.Crop)
                    FullscreenRemote("舞台之夜","酷唱 KTV",playing,favorite,vocal,volume,position,245000,
                        { command ->
                            commands.add(command)
                            when (command) {
                                Transport.TOGGLE -> playing = !playing
                                Transport.PAUSE -> playing = false
                                Transport.PLAY -> playing = true
                                Transport.FAVORITE -> favorite = !favorite
                                Transport.VOCAL -> vocal = !vocal
                                else -> Unit
                            }
                        },{position=it},{volume=it},{closed++})
                }
            }
        }
        fun idle(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
        fun shot(name: String = "", dialog: Boolean = false): Bitmap {
            val bitmap = Bitmap.createBitmap(root.width,root.height,Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            root.draw(canvas)
            if (dialog) {
                val win = ShadowDialog.getLatestDialog().window!!.decorView
                canvas.translate((root.width-win.width)/2f,(root.height-win.height)/2f)
                win.draw(canvas)
            }
            if (name.isNotBlank()) File(System.getProperty("cinema.screens"),"remote-$name.png").outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.PNG,100,it)
            }
            return bitmap
        }
        fun send(code:Int, action:Int, repeat:Int=0, dialog:Boolean=false) {
            val now=SystemClock.uptimeMillis()
            val event=KeyEvent(now,now,action,code,repeat).apply { source=InputDevice.SOURCE_DPAD }
            if (dialog) ShadowDialog.getLatestDialog().dispatchKeyEvent(event)
            else activity.dispatchKeyEvent(event)
            idle(35)
        }
        fun key(code:Int, dialog:Boolean=false) {
            send(code,ACTION_DOWN,0,dialog)
            send(code,ACTION_UP,0,dialog)
            idle(70)
        }
        val ok=KEYCODE_DPAD_CENTER
        val right=KEYCODE_DPAD_RIGHT
        val left=KEYCODE_DPAD_LEFT
        val up=KEYCODE_DPAD_UP
        val down=KEYCODE_DPAD_DOWN
        idle(350)
        val initial=shot("start")
        idle(3500)
        assertTrue("still shown at 3850 ms",initial.sameAs(shot()))
        idle(500)
        val hidden=shot("hidden")
        assertFalse("bar hides after 4 s",initial.sameAs(hidden))
        send(ok,ACTION_DOWN)
        repeat(5) { send(ok,ACTION_DOWN,it+1) }
        send(ok,ACTION_UP)
        idle(300)
        assertTrue("wake OK only",commands.isEmpty() && initial.sameAs(shot()))
        idle(4350)
        assertTrue(hidden.sameAs(shot()))
        send(right,ACTION_DOWN)
        repeat(3) { send(right,ACTION_DOWN,it+1) }
        send(right,ACTION_UP)
        idle(300)
        assertTrue("wake direction only",initial.sameAs(shot()))
        key(ok)
        idle(5300)
        assertFalse(playing)
        assertFalse("paused controls persist",hidden.sameAs(shot("paused")))
        key(KEYCODE_ENTER)
        assertTrue(playing)
        idle(3300)
        key(right)
        val fav=shot("favorite")
        idle(1800)
        assertTrue("navigation extends timeout",fav.sameAs(shot()) && !initial.sameAs(fav))
        send(ok,ACTION_DOWN)
        repeat(4){send(ok,ACTION_DOWN,it+1)}
        send(ok,ACTION_UP)
        assertTrue(favorite)
        key(right);key(ok)
        assertTrue(vocal)
        key(right)
        val before=shot("controls")
        key(ok)
        val dialog=ShadowDialog.getLatestDialog()
        assertTrue("DSP opens",dialog!=null && dialog.isShowing)
        idle(5100)
        assertTrue("dialog preserves selection",before.sameAs(shot()))
        val dspBefore=KtvPlayerManager.dspSettings.value
        key(right,true);key(ok,true)
        assertEquals(1,KtvPlayerManager.dspSettings.value.channelMode)
        key(down,true);key(left,true)
        assertTrue("DSP slider moved",KtvPlayerManager.dspSettings.value.vocalCutDepth < dspBefore.vocalCutDepth)
        shot("tuning",true)
        dialog.onBackPressed()
        idle(400)
        assertTrue(!dialog.isShowing && before.sameAs(shot()))
        key(right);key(ok)
        assertEquals(Transport.NEXT,commands.last())
        key(right);key(ok);key(left)
        assertEquals(.70f,volume,.001f)
        shot("volume")
        key(KEYCODE_BACK)
        assertEquals(0,closed)
        key(left);key(up)
        key(right)
        assertEquals(72000L,position)
        shot("seek")
        key(left);key(down)
        assertEquals(62000L,position)
        key(ok)
        assertEquals(listOf(Transport.TOGGLE,Transport.TOGGLE,Transport.FAVORITE,Transport.VOCAL,Transport.NEXT,Transport.NEXT),commands)
        idle(4400)
        assertTrue(hidden.sameAs(shot()))
        key(KEYCODE_MEDIA_PAUSE)
        assertFalse(playing)
        key(KEYCODE_MEDIA_PLAY)
        assertTrue(playing)
        key(KEYCODE_MEDIA_NEXT)
        assertEquals(Transport.NEXT,commands.last())
        idle(4500)
        key(KEYCODE_BACK)
        assertEquals(1,closed)
        controller.pause().stop().destroy()
    }
}
