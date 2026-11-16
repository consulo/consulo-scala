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
import consulo.project.Project
import consulo.language.psi.{PsiDocumentManager, PsiElement}
import org.jetbrains.plugins.scala.codeInsight.messages.ScalaCodeInsightBundle
import org.jetbrains.plugins.scala.extensions._
import org.jetbrains.plugins.scala.lang.psi.ScalaPsiUtil
import org.jetbrains.plugins.scala.lang.psi.api.expr.{ScIf, ScParenthesisedExpr, ScReturn}
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory.createElementFromText
import org.jetbrains.plugins.scala.lang.psi.types.ScTypeExt
import org.jetbrains.plugins.scala.lang.psi.types.result.Typeable
import org.jetbrains.plugins.scala.project.{ProjectContext, ScalaFeatures}

@ExtensionImpl
@IntentionMetaData(ignoreId = "scala.ExpandBooleanIntention", fileExtensions = Array("scala"), categories = Array("Scala", "Boolean"))
final class ExpandBooleanIntention extends PsiElementBaseIntentionAction {

  import ExpandBooleanIntention._

  override def isAvailable(project: Project, editor: Editor, element: PsiElement): Boolean =
    findReturnParent(element).filter { statement =>
      val range = statement.getTextRange
      val offset = editor.getCaretModel.getOffset
      range.getStartOffset <= offset && offset <= range.getEndOffset
    }.collect {
      case ScReturn(Typeable(scType)) => scType.widen.canonicalText
    }.contains("Boolean")

  override def invoke(project: Project, editor: Editor, element: PsiElement): Unit = {
    val statement =
      findReturnParent(element).filter(_.isValid) match {
        case Some(element) => element
        case None => return
      }

    val expressionText = statement match {
      case ScReturn(ScParenthesisedExpr(ElementText(text))) => text
      case ScReturn(ElementText(text)) => text
      case _ => return
    }

    val start = statement.getTextRange.getStartOffset

    IntentionPreviewUtils.write { () =>
      implicit val context: ProjectContext = project
      implicit val features: ScalaFeatures = element
      val replacementText = s"if ($expressionText) { return true } else { return false }"
      val replacement = ScalaPsiUtil.convertIfToBracelessIfNeeded(createElementFromText[ScIf](replacementText, features), recursive = false)
      statement.replaceExpression(replacement, removeParenthesis = true)

      editor.getCaretModel.moveToOffset(start)
      PsiDocumentManager.getInstance(project).commitDocument(editor.getDocument)
    }
  }

  override def getText: LocalizeValue = LocalizeValue.of(ScalaCodeInsightBundle.message("expand.boolean.use.to.ifelse"))

  def getFamilyName: String = ScalaCodeInsightBundle.message("family.name.expand.boolean")
}

object ExpandBooleanIntention {
  private def findReturnParent(element: PsiElement): Option[ScReturn] =
    element.parentOfType(classOf[ScReturn], strict = false)
}
