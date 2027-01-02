package org.jetbrains.plugins.scala.codeInsight.intention.expression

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

import consulo.language.editor.rawHighlight.HighlightDisplayKey
import consulo.language.editor.intention.preview.IntentionPreviewUtils
import consulo.project.Project
import consulo.language.editor.inspection.scheme.InspectionProjectProfileManager
import consulo.language.psi.PsiElement
import consulo.language.psi.util.PsiTreeUtil
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.extensions.ParenthesizedElement.Ops
import org.jetbrains.plugins.scala.lang.psi.api.base.ScParenthesizedElement

@ExtensionImpl
class RemoveUnnecessaryParenthesesIntention extends ElementIntentionTool {
  override def getId: String = "scala.RemoveUnnecessaryParenthesesIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupExpressions())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.removeUnnecessaryParenthesesDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.removeUnnecessaryParenthesesBefore(), ScalaIntentionLocalize.removeUnnecessaryParenthesesAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaBundle.message("remove.unnecessary.parentheses"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (isAvailable(context.project, element)) getName else null

  private def isAvailable(project: Project, element: PsiElement): Boolean = {
    !isInspectionEnabledIn(project, "ScalaUnnecessaryParentheses") &&
      Option(PsiTreeUtil.getParentOfType(element, classOf[ScParenthesizedElement], false))
        .exists(_.isParenthesisRedundant)
  }

  private def isInspectionEnabledIn(project: Project, id: String) =
    Option(HighlightDisplayKey.find(id)).exists(
      InspectionProjectProfileManager.getInstance(project).getCurrentProfile.isToolEnabled)

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    Option(PsiTreeUtil.getParentOfType(element, classOf[ScParenthesizedElement])).foreach {
      case expr if expr.isNestedParenthesis => applyFix(context, expr)
      case expr if expr.isParenthesisRedundant =>
        IntentionPreviewUtils.write { () =>
          expr.doStripParentheses()
        }
      case _ =>
    }
  }
}
