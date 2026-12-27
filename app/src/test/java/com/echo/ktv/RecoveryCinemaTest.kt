package com.echo.ktv

import com.echo.ktv.api.*
import com.echo.ktv.playback.*
import com.echo.ktv.playback.KtvPlayerManager as M
import com.echo.ktv.server.KtvServerService
import android.os.Looper
import java.io.File
import java.net.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

class LoopbackService : KtvServerService() {
    override val bindHost = "127.0.0.1"
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[30])
class RecoveryCinemaTest {
    private val video = mutableMapOf<String,(Result<MvStreamResult>) -> Unit>()
    private val audio = mutableMapOf<String,(Result<String>) -> Unit>()
    private val ctx get() = RuntimeEnvironment.getApplication()
    private fun song(t:String) = SongItem(t,"甲",t,"123",100)
    private fun add(t:String) = M.addSongToQueue(song(t))
    private fun current(t:String?, vararg queue:String) {
        assertEquals(t,M.currentPlaying.value?.title)
        assertEquals(queue.toList(),M.playlist.value.map { it.title })
    }
    @Before fun init() {
        M.initialize(ctx)
        M.resolver = object: SourceResolver {
            override fun video(album:String,hash:String,title:String,callback:(Result<MvStreamResult>) -> Unit) { video[title]=callback }
            override fun audio(song:SongItem,callback:(Result<String>) -> Unit) { audio[song.title]=callback }
        }
    }
    @After fun close() { M.release(); M.resolver=Catalog }
    @Test fun playerEvents() {
        fun events() = M.javaClass.getDeclaredField("listener").apply { isAccessible=true }.get(M) as androidx.media3.common.Player.Listener
        val err=androidx.media3.common.PlaybackException("fixture",null,1000)
        add("A");add("B");add("C")
        video.getValue("A")(Result.success(MvStreamResult("file:///fake","A","甲","A")))
        val first=events()
        first.onPlayerError(err)
        audio.getValue("A")(Result.success("file:///fake2"))
        val fallback=events()
        first.onPlaybackStateChanged(4)
        current("A","B","C")
        fallback.onPlayerError(err)
        current("B","C")
        video.getValue("B")(Result.success(MvStreamResult("file:///fake3","B","甲","B")))
        val second=events()
        second.onPlaybackStateChanged(4)
        second.onPlaybackStateChanged(4)
        current("C")
        assertTrue(M.history.value.isEmpty())
    }
    @Test fun race() {
        add("A");add("B");add("C");current("A","B","C")
        assertEquals(setOf("A"),video.keys)
        M.skipCurrent()
        video.getValue("A")(Result.success(MvStreamResult("file:///stale","A","甲","A")))
        current("B","C")
        val p=M.getPlayer()!!
        p.prepare()
        repeat(8){Thread.sleep(25);shadowOf(Looper.getMainLooper()).idle()}
        assertEquals(4,p.playbackState)
        current("B","C")
        video.getValue("B")(Result.failure(Exception()))
        M.skipCurrent()
        audio.getValue("B")(Result.success("file:///old"))
        current("C")
        assertEquals(0,p.mediaItemCount)
        M.skipCurrent()
        video.getValue("C")(Result.success(MvStreamResult("file:///dummy","C","甲","C")))
        current(null)
        assertTrue(M.history.value.isEmpty())
    }
    @Test fun releaseAndTimeout() {
        add("A");add("B");M.release()
        M.initialize(ctx);add("C");add("D")
        video.getValue("A")(Result.success(MvStreamResult("file:///dummy","A","甲","A")))
        current("C","D")
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(61))
        current("D")
        audio.getValue("C")(Result.success("file:///late"))
        assertEquals(0,M.getPlayer()!!.mediaItemCount)
    }
    @Test fun audioAndRecovery() {
        add("A");M.addSongToQueue(song("B").copy(audioOnly=true));add("C")
        video.getValue("A")(Result.failure(Exception()))
        audio.getValue("A")(Result.failure(Exception()))
        current("B","C");assertFalse(video.containsKey("B"))
        audio.getValue("B")(Result.failure(Exception()))
        current("C")
        val wrong="""{"name":"C","artists":[{"name":"乙"}],"id":1}"""
        val right="""{"name":"C","artists":[{"name":"甲"}],"id":2}"""
        assertNull(KugouApi.matchingAudioId("""{"result":{"songs":[$wrong]}}""",song("C")))
        assertEquals(2L,KugouApi.matchingAudioId("""{"result":{"songs":[$wrong,$right]}}""",song("C")))
    }
    @Test fun cacheAndFavorites() {
        val dir=File(ctx.filesDir,"ktv_cache").apply { mkdirs() }
        val file=File(dir,"legacy.mp4").apply { writeText("fixture") }
        val song=song("A").copy(mvHash="LEGACY")
        assertEquals(file,cachedMedia(ctx.filesDir,song))
        assertNull(cachedMedia(ctx.filesDir,song.copy(audioOnly=true)))
        M.toggleFavorite(song.copy(artist="乙",hash="other"))
        M.addSongToQueue(song.copy(cachedFile=file.name))
        assertTrue(video.isEmpty()); assertTrue(M.currentPlaying.value is PlayableItem.Mv)
        assertFalse(M.isCurrentFavorited())
        M.toggleCurrentFavorite();assertTrue(M.isCurrentFavorited())
        M.toggleCurrentFavorite();assertFalse(M.isCurrentFavorited())
        assertEquals("乙",M.favorites.value.single().artist)
        file.delete();M.skipCurrent();M.addSongToQueue(song)
        assertTrue(video.containsKey("A"))
    }
    @Test fun phone() {
        val service=Robolectric.buildService(LoopbackService::class.java).create()
        val replies=mutableListOf<Int>()
        try {
            val client=kotlin.concurrent.thread {
                fun request(path:String,body:String?=null):String {
                    val c=URL("http://127.0.0.1:19986"+path).openConnection(Proxy.NO_PROXY) as HttpURLConnection
                    c.connectTimeout=2000;c.readTimeout=4000
                    if(body!=null) {
                        c.doOutput=true;c.setRequestProperty("Content-Type","application/json")
                        c.outputStream.use { it.write(body.toByteArray()) }
                    }
                    replies.add(c.responseCode)
                    return c.inputStream.bufferedReader().use { it.readText() }.also { c.disconnect() }
                }
                request("/");request("/api/playlist");request("/api/status")
                request("/api/add","""{"title":"A","artist":"甲","hash":"test","type":"song"}""")
                request("/api/control","""{"action":"volume","value":0.8}""")
                println(request("/api/status"))
            }
            val end=System.currentTimeMillis()+14000
            while(client.isAlive && System.currentTimeMillis()<end) {
                shadowOf(Looper.getMainLooper()).idle();client.join(10)
            }
            assertFalse(client.isAlive);assertEquals(List(6){200},replies)
            current("A");assertTrue(audio.containsKey("A"));assertTrue(video.isEmpty())
            assertEquals(.8f,M.musicVolume.value)
        } finally { service.destroy() }
    }
}
