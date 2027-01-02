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
import org.jetbrains.plugins.scala.lang.psi.ScalaPsiUtil
import org.jetbrains.plugins.scala.lang.psi.api.expr.{ScBlockExpr, ScExpression, ScIf, ScInfixExpr}
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory.createElementFromText
import org.jetbrains.plugins.scala.project.{ProjectContext, ScalaFeatures}

@ExtensionImpl
final class InvertIfConditionIntention extends ElementIntentionTool with DumbAware {
  import InvertIfConditionIntention._

  override def getId: String = "scala.InvertIfConditionIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupControlFlow())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.invertIfConditionDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.invertIfConditionBefore(), ScalaIntentionLocalize.invertIfConditionAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaCodeInsightBundle.message("family.name.invert.if.condition"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (isAvailable(context.editor, element)) getName else null

  private def isAvailable(editor: Editor, element: PsiElement): Boolean = {
    val ifStmt: ScIf = PsiTreeUtil.getParentOfType(element, classOf[ScIf], false)
    if (ifStmt == null) return false

    val thenExpression = ifStmt.thenExpression.orNull
    if (thenExpression == null) return false

    val condition = ifStmt.condition.orNull
    if (condition == null) return false

    val elseExpression = ifStmt.elseExpression.orNull
    val offset = editor.getCaretModel.getOffset

    val caretIsOnIf = ifStmt.getTextRange.getStartOffset <= offset && offset < condition.getTextRange.getStartOffset
    val caretIsOnElse = isCaretOnElse(thenExpression, elseExpression, offset)

    caretIsOnIf ||
      caretIsOnElse ||
      condition.getTextRange.contains(offset) ||
      ifStmt.thenKeyword.exists(_.getTextRange.contains(offset))
  }

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    val project = context.project
    val editor = context.editor
    val ifStmt: ScIf = PsiTreeUtil.getParentOfType(element, classOf[ScIf], false)
    if (ifStmt == null || !ifStmt.isValid) return

    implicit val ctx: ProjectContext = element.getManager
    implicit val features: ScalaFeatures = element

    val condition = ifStmt.condition.orNull
    val thenExpression = ifStmt.thenExpression.orNull
    val elseExpression = ifStmt.elseExpression.orNull

    val newCondition: String = condition match {
      case ScInfixExpr.withAssoc(base, operation, argument) =>
        val refName = operation.refName

        def negateBoolOperation(expression: ScExpression) = refName match {
          case "||" | "&&" => negate(expression)
          case _ => expression.getText
        }

        s"${negateBoolOperation(base)} ${Replacement(refName)} ${negateBoolOperation(argument)}"
      case _ =>
        negate(condition)
    }

    val newThenExpression: String = elseExpression match {
      case null => "{\n\n}"
      case block: ScBlockExpr => block.getText
      case expr => "{\n" + expr.getText + "\n}"
    }

    val newElseExpression: String = thenExpression match {
      case block: ScBlockExpr => block.getText
      case expr => "{\n" + expr.getText + "\n}"
    }

    val newIfElseText = s"if ($newCondition) $newThenExpression else $newElseExpression"

    val caretModel = editor.getCaretModel
    val oldCaretWasOnElse = isCaretOnElse(thenExpression, elseExpression, caretModel.getOffset)

    IntentionPreviewUtils.write { () =>
      val newIfStmtDummy = ScalaPsiUtil.convertIfToBracelessIfNeeded(createElementFromText[ScIf](newIfElseText, features), recursive = true)
      val newIfStmt = ifStmt.replaceExpression(newIfStmtDummy, removeParenthesis = true)
      PsiDocumentManager.getInstance(project).commitDocument(editor.getDocument)

      if (oldCaretWasOnElse) {
        for {
          newIf <- newIfStmt.toOption.filterByType[ScIf]
          newThen <- newIf.thenExpression
          lastChild <- newThen.lastChild
          // move caret either after '}' or after last statement in braceless block
          offset = if (lastChild.isWhitespace) lastChild.startOffset else lastChild.endOffset
        } caretModel.moveToOffset(offset)
      }
    }
  }

  private def isCaretOnElse(thenBranch: ScExpression, elseBranch: ScExpression, offset: Int) = {
    elseBranch != null &&
      thenBranch.getTextRange.getEndOffset <= offset && offset < elseBranch.getTextRange.getStartOffset
  }
}

object InvertIfConditionIntention {
  private val Replacement = Map(
    "==" -> "!=",
    "!=" -> "==",
    ">" -> "<=",
    "<" -> ">=",
    ">=" -> "<",
    "<=" -> ">",
    "&&" -> "||",
    "||" -> "&&"
  )
}
