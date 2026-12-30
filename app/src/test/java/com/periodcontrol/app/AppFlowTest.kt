package com.periodcontrol.app

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.core.content.FileProvider
import androidx.core.content.IntentCompat
import com.periodcontrol.app.data.BackupCodec
import com.periodcontrol.app.data.UserData
import com.periodcontrol.app.domain.FlowIntensity
import com.periodcontrol.app.domain.PeriodRecord
import com.periodcontrol.app.domain.Profile
import com.periodcontrol.app.domain.Symptom
import com.periodcontrol.app.domain.ThemeMode
import com.periodcontrol.app.ui.long
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import java.io.File
import java.time.LocalDate
import java.util.UUID

/** Percorre o app como a pessoa faria, com o banco real. Cada fluxo é uma classe para rodar em processo próprio. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "pt-rBR-w400dp-h860dp-xhdpi")
abstract class AppFlow {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    protected val repository get() = (rule.activity.application as PeriodControlApp).repository
    protected val today = LocalDate.now()

    protected fun periods() = runBlocking { repository.load()?.periods.orEmpty() }
    protected fun waitText(text: String) = rule.waitUntilAtLeastOneExists(hasText(text, substring = true), 15_000)
    protected fun tap(text: String) = rule.onNodeWithText(text).performClick()

    protected fun seed(theme: ThemeMode, vararg periods: PeriodRecord) {
        waitText("Vamos nos conhecer")
        runBlocking {
            repository.replaceAll(
                UserData(Profile("Ana", 28, today, themeMode = theme), periods.toList(),
                    mapOf(today.minusDays(1) to setOf(Symptom.CRAMPS))),
            )
        }
        waitText("Oi, Ana!")
    }

    protected fun period(daysAgo: Long, days: Long?) = today.minusDays(daysAgo).let {
        PeriodRecord(UUID.randomUUID().toString(), it, days?.let { d -> it.plusDays(d - 1) }, FlowIntensity.MODERATE)
    }

    protected fun shot(name: String) {
        rule.waitForIdle()
        val dir = System.getenv("SCREENSHOT_DIR") ?: return
        File(dir, "$name.png").outputStream().use {
            rule.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}

class OnboardingFlowTest : AppFlow() {
    @Test fun `cadastro inicial leva a tela de hoje`() {
        waitText("Vamos nos conhecer")
        rule.onNode(hasSetTextAction() and hasText("Como quer que eu chame você?")).performTextInput("Ana")
        rule.onNode(hasSetTextAction() and hasText("Sua idade")).performTextInput("28")
        rule.onNodeWithText("Escolher data").performScrollTo().performClick()
        rule.onAllNodes(hasText(today.year.toString(), substring = true) and hasText("Hoje", substring = true))
            .onFirst().performClick()
        tap("Confirmar")
        rule.waitForIdle()
        shot("cadastro")
        rule.onNodeWithText("Começar").performScrollTo().performClick()
        waitText("Oi, Ana!")
        val saved = periods().single()
        assertEquals(today, saved.startDate)
        assertEquals(null, saved.endDate)
    }
}

class PeriodButtonFlowTest : AppFlow() {
    @Test fun `registra pelo botao com intensidade, conta os dias e marca o fim`() {
        seed(ThemeMode.LIGHT, period(58, 5), period(29, 5))
        shot("hoje-atraso")
        tap("Desceu")
        waitText("Registrar menstruação")
        tap("Intensa")
        shot("editor")
        tap("Salvar")
        waitText("1º dia")
        assertEquals(FlowIntensity.HEAVY, periods().last().flow)
        assertEquals(null, periods().last().endDate)

        tap("Marcar o fim")
        waitText("Editar menstruação")
        tap("Salvar")
        waitText("terminou hoje")
        assertEquals(today, periods().last().endDate)
    }
}

class CalendarFlowTest : AppFlow() {
    @Test fun `calendario registra em um dia passado e guarda sintomas`() {
        seed(ThemeMode.DARK, period(70, 5), period(2, null))
        shot("hoje-escuro")
        tap("Calendário")
        rule.waitForIdle()
        shot("calendario-escuro")

        // Volta até o mês do dia que será registrado.
        val day = today.minusDays(37)
        val months = (today.year * 12 + today.monthValue) - (day.year * 12 + day.monthValue)
        repeat(months) { rule.onNode(hasContentDescription("Mês anterior")).performClick() }
        rule.onNode(hasContentDescription(day.long(), substring = true)).performClick()
        waitText("Como você se sentiu?")
        tap("Cólica")
        rule.waitUntil(10_000) { runBlocking { repository.load()!!.symptoms[day] } == setOf(Symptom.CRAMPS) }
        shot("dia")
        tap("Desceu neste dia")
        waitText("Registrar menstruação")
        tap("Salvar")
        rule.waitUntil(10_000) { periods().size == 3 }
        assertEquals(day, periods()[1].startDate)
        assertEquals(day.plusDays(4), periods()[1].endDate)
    }
}

class SettingsFlowTest : AppFlow() {
    @Test fun `ajustes aparecem e apagar tudo volta ao cadastro`() {
        seed(ThemeMode.LIGHT, period(12, 5))
        shot("hoje-claro")
        rule.onNodeWithText("Duração do ciclo").assertDoesNotExist()
        rule.onNodeWithText("Ver detalhes").performScrollTo().performClick()
        rule.onNodeWithText("Duração do ciclo").assertExists()
        shot("hoje-detalhes")
        tap("Calendário"); shot("calendario-claro")
        tap("Ajustes"); shot("ajustes")
        tap("Editar")
        rule.onNode(hasSetTextAction() and hasText("Sua idade")).performTextReplacement("29")
        shot("ajustes-editando")
        rule.onNodeWithText("Salvar").performScrollTo().performClick()
        waitText("Ana, 29 anos")
        rule.onNodeWithText("Apagar todos os dados").performScrollTo().performClick()
        rule.onAllNodesWithText("Excluir").onFirst().performClick()
        waitText("Vamos nos conhecer")
        assertEquals(0, periods().size)
    }
}

/** O FileProvider só reconhece caminhos com "/", então falha ao rodar no Windows; no Android, funciona. */
@Implements(FileProvider::class)
class ShadowFileProvider {
    companion object {
        lateinit var shared: File

        @JvmStatic
        @Implementation
        fun getUriForFile(context: Context, authority: String, file: File): Uri {
            assertEquals(File(context.cacheDir, "backup"), file.parentFile)
            assertNotNull(context.packageManager.resolveContentProvider(authority, 0))
            shared = file
            return Uri.parse("content://$authority/backup/${file.name}")
        }
    }
}

@Config(shadows = [ShadowFileProvider::class], instrumentedPackages = ["androidx.core.content"])
class BackupFlowTest
 : AppFlow() {
    @Test fun `backup com senha abre o compartilhamento com o arquivo criptografado`() {
        seed(ThemeMode.LIGHT, period(12, 5))
        tap("Ajustes")
        rule.onNodeWithText("Fazer backup").performScrollTo().performClick()
        rule.onNode(hasSetTextAction() and hasText("Senha do backup")).performTextInput("senha-forte")
        rule.onNode(hasSetTextAction() and hasText("Repita a senha")).performTextInput("senha-forte")
        shot("backup")
        rule.onNodeWithText("Enviar para…").performScrollTo().performClick()

        var chooser: Intent? = null
        rule.waitUntil(30_000) { shadowOf(rule.activity).nextStartedActivity?.also { chooser = it } != null }
        assertEquals(Intent.ACTION_CHOOSER, chooser?.action)
        val send = IntentCompat.getParcelableExtra(chooser!!, Intent.EXTRA_INTENT, Intent::class.java)!!
        val uri = IntentCompat.getParcelableExtra(send, Intent.EXTRA_STREAM, Uri::class.java)!!
        assertEquals("content", uri.scheme)
        val bytes = ShadowFileProvider.shared.readBytes()
        assertEquals(runBlocking { repository.load() }, BackupCodec.decrypt(bytes, "senha-forte", today))
    }
}
