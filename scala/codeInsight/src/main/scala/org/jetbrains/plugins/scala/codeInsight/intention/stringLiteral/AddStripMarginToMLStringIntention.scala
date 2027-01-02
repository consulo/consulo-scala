package org.jetbrains.plugins.scala
package codeInsight
package intention
package stringLiteral

import org.jetbrains.plugins.scala.api.ScalaFileType
import org.jetbrains.plugins.scala.api.ScalaLanguage
import consulo.language.Language
import consulo.language.editor.intention.ElementIntentionTool
import consulo.language.editor.intention.IntentionContext
import consulo.language.editor.intention.IntentionExample
import consulo.scala.localize.ScalaIntentionLocalize
import java.util
import consulo.localize.LocalizeValue
import org.jetbrains.plugins.scala.codeInsight.messages.ScalaCodeInsightBundle
import consulo.annotation.component.ExtensionImpl

import consulo.language.codeStyle.CodeStyle
import consulo.language.editor.intention.preview.IntentionPreviewUtils
import consulo.application.dumb.DumbAware
import consulo.project.Project
import consulo.language.psi.PsiElement
import org.jetbrains.plugins.scala.lang.formatting.settings.ScalaCodeStyleSettings
import org.jetbrains.plugins.scala.util.MultilineStringUtil.{hasMarginChars, hasStripMarginCall}

@ExtensionImpl
final class AddStripMarginToMLStringIntention extends ElementIntentionTool with DumbAware {
  override def getId: String = "scala.AddStripMarginToMLStringIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupStrings())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.addStripMarginToMlStringDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.addStripMarginToMlStringBefore(), ScalaIntentionLocalize.addStripMarginToMlStringAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaCodeInsightBundle.message("family.name.add.stripmargin"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (isAvailable(context.project, element)) LocalizeValue.of(ScalaCodeInsightBundle.message("add.stripmargin")) else null

  private def isAvailable(project: Project, element: PsiElement): Boolean =
    element.getNode.getElementType match {
      case lang.lexer.ScalaTokenTypes.tMULTILINE_STRING if element.getText.contains("\n") =>
        !hasStripMarginCall(element) && hasMarginChars(element, getMarginChar(project))
      case _ => false
    }

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    val project = context.project
    val editor = context.editor
    val suffix = getMarginChar(project) match {
      case "|" => ""
      case marginChar => "(\'" + marginChar + "\')"
    }

    IntentionPreviewUtils.write { () =>
      editor.getDocument.insertString(element.getTextRange.getEndOffset, ".stripMargin" + suffix)
    }
  }

  private def getMarginChar(project: Project): String =
    ScalaCodeStyleSettings.of(CodeStyle.getSettings(project)).MULTILINE_STRING_MARGIN_CHAR
}
