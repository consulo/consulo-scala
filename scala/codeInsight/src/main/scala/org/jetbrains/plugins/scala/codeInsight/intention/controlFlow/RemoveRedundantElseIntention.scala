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
import consulo.language.psi.{PsiDocumentManager, PsiElement, PsiManager}
import org.jetbrains.plugins.scala.codeInsight.messages.ScalaCodeInsightBundle
import org.jetbrains.plugins.scala.extensions.*
import org.jetbrains.plugins.scala.lang.lexer.ScalaTokenTypes
import org.jetbrains.plugins.scala.lang.psi.api.expr.*
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory.createNewLine

import scala.collection.immutable.ArraySeq

@ExtensionImpl
final class RemoveRedundantElseIntention extends ElementIntentionTool with DumbAware {
  override def getId: String = "scala.RemoveRedundantElseIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupControlFlow())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.removeRedundantElseDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.removeRedundantElseBefore(), ScalaIntentionLocalize.removeRedundantElseAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaCodeInsightBundle.message("family.name.remove.redundant.else"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (isAvailable(context.editor, element)) LocalizeValue.of(ScalaCodeInsightBundle.message("remove.redundant.else")) else null

  private def isAvailable(editor: Editor, element: PsiElement): Boolean = {
    val ifStmt: ScIf = PsiTreeUtil.getParentOfType(element, classOf[ScIf], false)
    if (ifStmt == null) return false

    val thenBranch = ifStmt.thenExpression.orNull
    val elseBranch = ifStmt.elseExpression.orNull
    val condition = ifStmt.condition.orNull
    if (thenBranch == null || elseBranch == null || condition == null) return false

    val offset = editor.getCaretModel.getOffset
    if (!(thenBranch.getTextRange.getEndOffset <= offset && offset <= elseBranch.getTextRange.getStartOffset))
      return false

    thenBranch match {
      case tb: ScBlockExpr =>
        val lastExpr = tb.resultExpression.orNull
        if (lastExpr == null) return false
        if (lastExpr.is[ScReturn, ScThrow]) return true
        false
      case e: ScExpression =>
        if (e.is[ScReturn, ScThrow]) return true
        false
    }
  }

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    val project = context.project
    val editor = context.editor
    for {
      ifStmt <- Option(PsiTreeUtil.getParentOfType(element, classOf[ScIf], false))
      if ifStmt.isValid
      thenBranch <- ifStmt.thenExpression
      elseKeyWord = thenBranch.getNextSiblingNotWhitespaceComment
      elseBranch <- ifStmt.elseExpression
      children = elseBranch.copy().children.to(ArraySeq)
      from <- children.find(_.getNode.getElementType != ScalaTokenTypes.tLBRACE)
      to <- children.findLast(_.getNode.getElementType != ScalaTokenTypes.tRBRACE)
    } {
      IntentionPreviewUtils.write { () =>
        elseKeyWord.delete()
        elseBranch.delete()
        val adjustedFrom = if (from.isWhitespace) from.nextSibling.getOrElse(from) else from
        ifStmt.getParent.addRangeAfter(adjustedFrom, to, ifStmt)
        ifStmt.getParent.addAfter(createNewLine()(using PsiManager.getInstance(project)), ifStmt)
        PsiDocumentManager.getInstance(project).commitDocument(editor.getDocument)
      }
    }
  }
}
