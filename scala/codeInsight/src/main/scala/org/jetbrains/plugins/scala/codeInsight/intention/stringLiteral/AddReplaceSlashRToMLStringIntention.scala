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
import consulo.annotation.component.ExtensionImpl

import consulo.language.editor.intention.preview.IntentionPreviewUtils
import consulo.application.dumb.DumbAware
import consulo.language.psi.PsiElement
import org.jetbrains.plugins.scala.codeInsight.messages.ScalaCodeInsightBundle

@ExtensionImpl
final class AddReplaceSlashRToMLStringIntention extends ElementIntentionTool with DumbAware {
  override def getId: String = "scala.AddReplaceSlashRToMLStringIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupStrings())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.addReplaceSlashRToMlStringDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.addReplaceSlashRToMlStringBefore(), ScalaIntentionLocalize.addReplaceSlashRToMlStringAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaCodeInsightBundle.message("family.name.add.replace.call"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (isAvailable(element)) LocalizeValue.of(ScalaCodeInsightBundle.message("add.replace.call")) else null

  private def isAvailable(element: PsiElement): Boolean =
    element.getNode.getElementType match {
      case lang.lexer.ScalaTokenTypes.tMULTILINE_STRING if element.getText.contains("\n") =>
        import org.jetbrains.plugins.scala.util.MultilineStringUtil._
        val calls = findAllMethodCallsOnMLString(element, "replace")
        !containsArgs(calls, """"\r"""", "\"\"")
      case _ => false
    }

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    val editor = context.editor
    IntentionPreviewUtils.write { () =>
      editor.getDocument.insertString(element.getTextRange.getEndOffset, ".replace(\"\\r\", \"\")")
    }
  }
}
