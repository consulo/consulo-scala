package org.jetbrains.plugins.scala
package codeInsight
package intention
package booleans

import consulo.localize.LocalizeValue
import consulo.annotation.component.ExtensionImpl
import consulo.language.editor.intention.IntentionMetaData

import consulo.language.editor.intention.PsiElementBaseIntentionAction
import org.jetbrains.plugins.scala.compat.codeInsight.intention.preview.IntentionPreviewUtils
import consulo.codeEditor.Editor
import consulo.application.dumb.DumbAware
import consulo.project.Project
import consulo.language.psi.util.PsiTreeUtil
import consulo.language.psi.{PsiDocumentManager, PsiElement}
import org.jetbrains.plugins.scala.codeInsight.messages.ScalaCodeInsightBundle
import org.jetbrains.plugins.scala.extensions._
import org.jetbrains.plugins.scala.lang.psi.api.expr.ScInfixExpr
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory.createExpressionFromText

@ExtensionImpl
@IntentionMetaData(ignoreId = "scala.ReplaceEqualsOrEqualityInInfixExprIntention", fileExtensions = Array("scala"), categories = Array("Scala", "Boolean"))
final class ReplaceEqualsOrEqualityInInfixExprIntention extends PsiElementBaseIntentionAction with DumbAware {

  import ReplaceEqualsOrEqualityInInfixExprIntention._

  override def isAvailable(project: Project, editor: Editor, element: PsiElement): Boolean = {
    val infixExpr: ScInfixExpr = PsiTreeUtil.getParentOfType(element, classOf[ScInfixExpr], false)
    if (infixExpr == null) return false

    val operation = infixExpr.operation
    val refName = operation.refName

    Replacement.get(refName) match {
      case Some(replacement) if caretIsInRange(operation)(using editor) =>
        setText(LocalizeValue.of(ScalaCodeInsightBundle.message("replace.refname.with.replacement", refName, replacement)))
        true
      case _ => false
    }
  }

  override def invoke(project: Project, editor: Editor, element: PsiElement): Unit = {
    val infixExpr: ScInfixExpr = PsiTreeUtil.getParentOfType(element, classOf[ScInfixExpr], false)
    if (infixExpr == null || !infixExpr.isValid) return

    val ScInfixExpr.withAssoc(ElementText(baseText), operation, ElementText(argumentText)) = infixExpr

    import infixExpr.projectContext
    val start = infixExpr.getTextRange.getStartOffset

    val newInfixExpr =
      createExpressionFromText(s"$baseText ${Replacement(operation.refName)} $argumentText", element)
        .asInstanceOf[ScInfixExpr]

    val size = newInfixExpr.operation.nameId.getTextRange.getStartOffset -
      newInfixExpr.getTextRange.getStartOffset

    IntentionPreviewUtils.write { () =>
      infixExpr.replace(newInfixExpr)
      editor.getCaretModel.moveToOffset(start + size)
      PsiDocumentManager.getInstance(project).commitDocument(editor.getDocument)
    }
  }

  def getFamilyName: String = ScalaCodeInsightBundle.message("family.name.replace.equals.or.equality.in.infix.expression")
}

object ReplaceEqualsOrEqualityInInfixExprIntention {
  private val Replacement = Map(
    "equals" -> "==",
    "==" -> "equals"
  )
}
