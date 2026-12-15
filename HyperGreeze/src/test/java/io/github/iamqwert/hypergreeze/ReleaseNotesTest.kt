package io.github.iamqwert.hypergreeze

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM tests for the release-notes parsing shown in the update dialog:
 * language selection, the Atom HTML conversion, and line classification.
 */
class ReleaseNotesTest {

    private val bilingual = """
        ### 简体中文

        ---

        #### 保活与配置同步

        - **双进程配置同步重构**：`system_server` 现在直接监听变更。

        #### 界面与交互

        - 某项改进

        ### English

        ---

        #### Keep-Alive &amp; Config Sync

        - **Unified config sync**: both processes observe changes directly.
    """.trimIndent()

    @Test
    fun chineseSectionStopsAtEnglishHeading() {
        val section = ReleaseNotes.forLanguage(bilingual, chinese = true)
        assertTrue(section.contains("双进程配置同步重构"))
        assertTrue(!section.contains("Unified config sync"))
        assertTrue(!section.contains("### English"))
    }

    @Test
    fun englishSectionIsReturnedForEnglish() {
        val section = ReleaseNotes.forLanguage(bilingual, chinese = false)
        assertTrue(section.contains("Unified config sync"))
        assertTrue(!section.contains("双进程配置同步重构"))
    }

    @Test
    fun notesWithoutLanguageHeadingsAreUnchanged() {
        val single = "#### Fixes\n- Something fixed"
        assertEquals(single, ReleaseNotes.forLanguage(single, chinese = true))
    }

    @Test
    fun parseLinesClassifiesHeadingsBulletsAndParagraphs() {
        val lines = ReleaseNotes.parseLines(
            """
            ---
            #### 分类
            - **标题**：说明
            > 重要提示
            普通段落
            ### 忽略
            """.trimIndent()
        )
        assertEquals(
            listOf(
                ReleaseNoteLine.Section("分类"),
                ReleaseNoteLine.Bullet("**标题**：说明"),
                ReleaseNoteLine.Paragraph("重要提示"),
                ReleaseNoteLine.Paragraph("普通段落")
            ),
            lines
        )
    }

    @Test
    fun atomHtmlBecomesMarkdownLikeText() {
        val encoded = """
            &lt;h3&gt;简体中文&lt;/h3&gt;
            &lt;hr&gt;
            &lt;h4&gt;Keep-Alive &amp;amp; Config Sync&lt;/h4&gt;
            &lt;ul&gt;
            &lt;li&gt;&lt;strong&gt;Unified sync&lt;/strong&gt;: &lt;code&gt;system_server&lt;/code&gt; listens.&lt;/li&gt;
            &lt;li&gt;Plain item &lt;b&gt;bold&lt;/b&gt;&lt;/li&gt;
            &lt;/ul&gt;
        """.trimIndent()
        val markdown = ReleaseNotes.fromAtomHtml(encoded)
        assertTrue(markdown.contains("### 简体中文"))
        assertTrue(markdown.contains("#### Keep-Alive & Config Sync"))
        assertTrue(markdown.contains("- **Unified sync**: system_server listens."))
        assertTrue(markdown.contains("- Plain item **bold**"))
    }
}
