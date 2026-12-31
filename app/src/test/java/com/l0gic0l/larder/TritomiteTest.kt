package com.l0gic0l.larder

import android.content.ComponentName
import android.content.pm.PackageInfo
import android.content.pm.Signature
import android.os.Bundle
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.l0gic0l.larder.ai.LlmService
import com.l0gic0l.larder.ai.OldModel
import com.l0gic0l.larder.ai.OldModels
import com.l0gic0l.tritomite.client.IAnswer
import com.l0gic0l.tritomite.client.ITritomite
import com.l0gic0l.tritomite.client.Jobs
import com.l0gic0l.tritomite.client.Tritomite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.io.File
import java.io.RandomAccessFile

/** Larder with Tritomite, without it, and with a model of its own from older days. The files are sparse, so they take no space. */
@RunWith(AndroidJUnit4::class)
class TritomiteTest {
    private val app = ApplicationProvider.getApplicationContext<LarderApp>()
    private val c get() = app.container
    private val line = Tritomite(app)
    private val llm = LlmService(c.settings, line)
    private val old = OldModels(app, c.settings, line)
    private val gemma get() = File(old.dir(), "gemma-4-E2B-it.litertlm")
    private val mine get() = File(old.dir(), "imported.litertlm")

    /** What Tritomite would do, without its engines. */
    private class Fake : ITritomite.Stub() {
        val parts = mutableListOf<String>()
        val given = mutableListOf<String>()
        var refuse: String? = null
        var asked: Bundle? = null
        var stopped = false
        var version = 1
        var blind = false
        val jobs = mutableListOf<String>()
        override fun state() = Bundle().apply { putInt(Jobs.VERSION_KEY, version); putStringArray(Jobs.READY, parts.toTypedArray()); putString(Jobs.MODEL, "Gemma") }
        override fun work(job: String, s: Bundle, input: ParcelFileDescriptor?, output: ParcelFileDescriptor?, answer: IAnswer) {
            asked = s
            jobs += job
            if (job == Jobs.LOOK && blind) { answer.failed("The model can't look at pictures here"); return }
            if (job == Jobs.GIVE) {
                refuse?.let { answer.failed(it); return }
                given += "${s.getString(Jobs.PART)} ${s.getString(Jobs.FILE)} ${s.getLong(Jobs.SIZE)} ${s.getString(Jobs.NAME)}"
                parts += s.getString(Jobs.PART)!!
                answer.done(null)
            } else if (s.getString(Jobs.PROMPT) != "wait") {
                answer.piece("<think></think>Whole "); answer.piece("milk")
                answer.done(Bundle().apply { putString(Jobs.TEXT, "<think></think>Whole milk ") })
            }
        }
        override fun stop(answer: IAnswer) { stopped = true; answer.failed("Stopped") }
    }
    private val fake = Fake()

    private fun install() {
        val key = arrayOf(Signature("0a"))
        val pm = shadowOf(app.packageManager)
        pm.getInternalMutablePackageInfo(app.packageName).signatures = key
        @Suppress("DEPRECATION")
        pm.installPackage(PackageInfo().apply { packageName = Tritomite.PACKAGE; signatures = key })
        shadowOf(app).setComponentNameAndServiceForBindService(ComponentName(Tritomite.PACKAGE, "x"), fake)
        shadowOf(app).setBindServiceCallsOnServiceConnectedDirectly(true)
    }

    private fun model(f: File, size: Long) = f.also { it.parentFile!!.mkdirs(); RandomAccessFile(it, "rw").use { r -> r.write("LITERTLM".toByteArray()); r.setLength(size) } }
    private fun talk(block: suspend () -> Unit): Unit = runBlocking(Dispatchers.Default) { withTimeout(20_000) { block() } }

    @Before fun tidy(): Unit = runBlocking { old.dir().deleteRecursively(); c.settings.forgetModels(); c.settings.setAi(true) }

    @Test fun withoutItLarderKeepsItsModelAndGetsBy() = talk {
        model(mine, 3_000_000)
        assertFalse(llm.isAvailable())
        old.move()
        assertEquals(OldModel.Waiting(3_000_000), old.state.value)
        assertTrue(mine.exists())
        assertEquals("Tritomite isn't installed", llm.describe())
        assertTrue(runCatching { llm.complete("s", "p") }.isFailure)
    }

    @Test fun answers() = talk {
        install(); assertFalse("no model yet", llm.isAvailable())
        fake.parts += Jobs.PART_TEXT
        assertTrue(llm.isAvailable())
        assertEquals("Whole milk", llm.complete("s", "GV WHL MLK", maxTokens = 7))
        assertEquals(7, fake.asked!!.getInt(Jobs.MOST))
        val seen = llm.stream("s", listOf("a" to "b"), "p").toList()
        assertEquals("Whole milk", seen.last()); assertEquals("Whole", seen.first())
        assertEquals(listOf("a", "b"), fake.asked!!.getStringArray(Jobs.HISTORY)!!.toList())
        c.settings.setAi(false)
        assertFalse(llm.isAvailable())
    }

    @Test fun looksAtAPictureWhereItCan() = talk {
        install(); fake.parts += Jobs.PART_TEXT
        suspend fun look() = llm.look("s", { if (it) "see" else "read" }, "{}", 9) { byteArrayOf(1, 2, 3) }
        llm.isAvailable(); assertEquals("Whole milk", look())
        assertEquals("an older Tritomite", listOf(Jobs.WRITE), fake.jobs); assertEquals("read", fake.asked!!.getString(Jobs.PROMPT))
        fake.version = 4; fake.jobs.clear()
        llm.isAvailable(); look()
        assertEquals(listOf(Jobs.LOOK), fake.jobs); assertEquals("see", fake.asked!!.getString(Jobs.PROMPT)); assertEquals("{}", fake.asked!!.getString(Jobs.FORM))
        fake.blind = true; fake.jobs.clear()
        assertEquals("Whole milk", look())
        assertEquals("a model without eyes", listOf(Jobs.LOOK, Jobs.WRITE), fake.jobs)
    }

    @Test fun readsAPackage() = talk {
        val eyes = object : com.l0gic0l.larder.ocr.Ocr(app) {
            override suspend fun label(uri: android.net.Uri) = if (uri.path == "/lid") Label("EXP 03/27", listOf("EXP 03/27")) else Label("Whole Milk\nGreat Value\nVitamin D\nOne Gallon", listOf("Whole Milk", "Great Value"))
        }
        val p = com.l0gic0l.larder.data.PackageReader(app, eyes, llm).read(listOf("file:///front", "file:///lid").map(android.net.Uri::parse))!!
        assertEquals("Whole Milk", p.name)
        assertEquals(java.time.LocalDate.of(2027, 3, 31), p.expiry)
    }

    @Test fun aStoppedRequestIsAnErrorAndTheNextOneWorks() = talk {
        install()
        val asked = runBlocking(Dispatchers.Default) {
            val a = async { runCatching { llm.complete("s", "wait") } }
            while (fake.asked == null) delay(5)
            llm.cancelCurrent()
            a.await()
        }
        assertTrue("${asked.exceptionOrNull()}", asked.exceptionOrNull() is IllegalStateException && asked.exceptionOrNull() !is kotlinx.coroutines.CancellationException)
        assertTrue(fake.stopped)
        assertEquals("Whole milk", llm.complete("s", "p"))
    }

    @Test fun handsItsModelsOver() = talk {
        install()
        model(gemma, 2_588_147_712); model(mine, 3_000_000)
        old.move()
        assertEquals(listOf("own_text imported.litertlm 3000000 null", "text gemma-4-E2B-it.litertlm 2588147712 null"), fake.given)
        assertEquals(OldModel.None, old.state.value)
        assertFalse(old.dir().exists())
    }

    @Test fun whatTritomiteHasIsNotSentAgain() = talk {
        install(); fake.parts += Jobs.PART_TEXT
        model(gemma, 2_588_147_712)
        old.move()
        assertTrue(fake.given.isEmpty()); assertFalse(gemma.exists())
    }

    @Test fun aRefusedModelStays() = talk {
        install(); fake.refuse = "There is not enough free space on this phone"
        model(mine, 3_000_000)
        old.move()
        assertEquals(OldModel.Failed(fake.refuse!!), old.state.value)
        assertTrue(mine.exists())
        fake.refuse = null
        old.move(); assertTrue("waits to be asked", fake.given.isEmpty())
        old.move(again = true)
        assertEquals(1, fake.given.size); assertFalse(mine.exists())
    }

    @Test fun halfADownloadIsThrownAway() = talk {
        install()
        model(gemma, 1_000_000_000)
        old.move()
        assertTrue(fake.given.isEmpty()); assertFalse(old.dir().exists())
    }
}
