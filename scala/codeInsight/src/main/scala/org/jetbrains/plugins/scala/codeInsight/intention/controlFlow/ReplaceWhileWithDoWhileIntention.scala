package org.jetbrains.plugins.scala
package codeInsight
package intention
package controlFlow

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
import consulo.codeEditor.Editor
import consulo.application.dumb.DumbAware
import consulo.language.psi.util.PsiTreeUtil
import consulo.language.psi.{PsiDocumentManager, PsiElement}
import org.jetbrains.plugins.scala.codeInsight.messages.ScalaCodeInsightBundle
import org.jetbrains.plugins.scala.extensions._
import org.jetbrains.plugins.scala.lang.psi.api.expr.ScWhile
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory.createExpressionFromText

@ExtensionImpl
final class ReplaceWhileWithDoWhileIntention extends ElementIntentionTool with DumbAware {
  override def getId: String = "scala.ReplaceWhileWithDoWhileIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupControlFlow())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.replaceWhileWithDoWhileDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.replaceWhileWithDoWhileBefore(), ScalaIntentionLocalize.replaceWhileWithDoWhileAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaCodeInsightBundle.message("family.name.replace.while.with.do.while"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (isAvailable(context.editor, element)) getName else null

  private def isAvailable(editor: Editor, element: PsiElement): Boolean = {
    if (element.isInScala3File) return false

    val result =
      for {
        whileStmt <- Option(PsiTreeUtil.getParentOfType(element, classOf[ScWhile], false))
        condition <- whileStmt.condition
        _ <- whileStmt.expression
      } yield {
        val offset = editor.getCaretModel.getOffset
        offset >= whileStmt.getTextRange.getStartOffset && offset < condition.getTextRange.getStartOffset
      }

    result.contains(true)
  }

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    val project = context.project
    val editor = context.editor
    val whileStmt: ScWhile = PsiTreeUtil.getParentOfType(element, classOf[ScWhile])
    if (whileStmt == null || !whileStmt.isValid) return

    for {
      condition <- whileStmt.condition
      body <- whileStmt.expression
    } {
      val condText = condition.getText
      val bodyText = body.getText

      val newStmtText = s"if ($condText) {\n do $bodyText while ($condText)\n}"

      val newStmt = createExpressionFromText(newStmtText, element)(using element.getManager)

      IntentionPreviewUtils.write { () =>
        whileStmt.replaceExpression(newStmt, removeParenthesis = true)
        PsiDocumentManager.getInstance(project).commitDocument(editor.getDocument)
      }
    }
  }
}
