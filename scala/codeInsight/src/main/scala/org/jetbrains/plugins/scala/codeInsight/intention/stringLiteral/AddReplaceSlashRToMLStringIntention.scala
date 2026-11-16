package org.jetbrains.plugins.scala
package codeInsight
package intention
package stringLiteral

import consulo.localize.LocalizeValue
import consulo.annotation.component.ExtensionImpl
import consulo.language.editor.intention.IntentionMetaData

import consulo.language.editor.intention.PsiElementBaseIntentionAction
import org.jetbrains.plugins.scala.compat.codeInsight.intention.preview.IntentionPreviewUtils
import consulo.codeEditor.Editor
import consulo.application.dumb.DumbAware
import consulo.project.Project
import consulo.language.psi.PsiElement
import org.jetbrains.plugins.scala.codeInsight.messages.ScalaCodeInsightBundle

@ExtensionImpl
@IntentionMetaData(ignoreId = "scala.AddReplaceSlashRToMLStringIntention", fileExtensions = Array("scala"), categories = Array("Scala", "Strings"))
final class AddReplaceSlashRToMLStringIntention extends PsiElementBaseIntentionAction with DumbAware {

  override def isAvailable(project: Project, editor: Editor, element: PsiElement): Boolean =
    element.getNode.getElementType match {
      case lang.lexer.ScalaTokenTypes.tMULTILINE_STRING if element.getText.contains("\n") =>
        import util.MultilineStringUtil._
        val calls = findAllMethodCallsOnMLString(element, "replace")
        !containsArgs(calls, """"\r"""", "\"\"")
      case _ => false
    }

  override def invoke(project: Project, editor: Editor, element: PsiElement): Unit = IntentionPreviewUtils.write { () =>
    editor.getDocument.insertString(element.getTextRange.getEndOffset, ".replace(\"\\r\", \"\")")
  }

  def getFamilyName: String = ScalaCodeInsightBundle.message("family.name.add.replace.call")

  override def getText: LocalizeValue = LocalizeValue.of(ScalaCodeInsightBundle.message("add.replace.call"))
}
