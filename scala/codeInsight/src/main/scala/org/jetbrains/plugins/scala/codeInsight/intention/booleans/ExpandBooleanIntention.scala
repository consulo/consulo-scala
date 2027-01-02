package org.jetbrains.plugins.scala
package codeInsight
package intention
package booleans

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
final class ExpandBooleanIntention extends ElementIntentionTool {
  import ExpandBooleanIntention._

  override def getId: String = "scala.ExpandBooleanIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupBoolean())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.expandBooleanDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.expandBooleanBefore(), ScalaIntentionLocalize.expandBooleanAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaCodeInsightBundle.message("family.name.expand.boolean"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (isAvailable(context.editor, element)) LocalizeValue.of(ScalaCodeInsightBundle.message("expand.boolean.use.to.ifelse")) else null

  private def isAvailable(editor: Editor, element: PsiElement): Boolean =
    findReturnParent(element).filter { statement =>
      val range = statement.getTextRange
      val offset = editor.getCaretModel.getOffset
      range.getStartOffset <= offset && offset <= range.getEndOffset
    }.collect {
      case ScReturn(Typeable(scType)) => scType.widen.canonicalText
    }.contains("Boolean")

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    val project = context.project
    val editor = context.editor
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
}

object ExpandBooleanIntention {
  private def findReturnParent(element: PsiElement): Option[ScReturn] =
    element.parentOfType(classOf[ScReturn], strict = false)
}
