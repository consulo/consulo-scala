package org.jetbrains.plugins.scala.codeInspection.typeAnnotation

import consulo.annotation.component.ExtensionImpl
import consulo.language.Language
import consulo.language.editor.rawHighlight.HighlightDisplayLevel
import org.jetbrains.plugins.scala.api.ScalaLanguage

import consulo.localize.LocalizeValue
import consulo.language.editor.rawHighlight.HighlightDisplayKey
import org.jetbrains.plugins.scala.compat.codeInsight.intention.preview.IntentionPreviewInfo
import consulo.language.editor.inspection.{LocalInspectionTool, LocalQuickFix, ProblemDescriptor, ProblemsHolder}
import consulo.project.Project
import consulo.language.psi.{PsiElement, PsiElementVisitor}
import org.jetbrains.plugins.scala.codeInspection.{PsiElementVisitorSimple, ScalaInspectionBundle}
import org.jetbrains.plugins.scala.extensions._
import org.jetbrains.plugins.scala.lang.psi.api.ScalaPsiElement
import org.jetbrains.plugins.scala.lang.psi.api.expr.{ScExpression, ScFunctionExpr, ScTypedExpression, ScUnderscoreSection}
import org.jetbrains.plugins.scala.lang.psi.api.statements.params.ScParameter
import org.jetbrains.plugins.scala.lang.psi.api.statements.{ScFunctionDefinition, ScPatternDefinition, ScVariableDefinition}
import org.jetbrains.plugins.scala.settings.annotations.ScalaTypeAnnotationSettings.TypeAnnotationReasons
import org.jetbrains.plugins.scala.settings.annotations._
import org.jetbrains.plugins.scala.util._
import org.jetbrains.plugins.scala.api.util._
import org.jetbrains.plugins.scala.language.util._
import org.jetbrains.plugins.scala.rt.util._
import org.jetbrains.plugins.scala.shared.util._


@ExtensionImpl
class TypeAnnotationInspection extends LocalInspectionTool {
  override def getDisplayName: LocalizeValue = LocalizeValue.of(ScalaInspectionBundle.message("displayname.type.annotation.required"))

  override def getGroupDisplayName: LocalizeValue = LocalizeValue.of(ScalaInspectionBundle.message("group.general"))

  override def getDefaultLevel: HighlightDisplayLevel = HighlightDisplayLevel.WARNING

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  import TypeAnnotationInspection._

  override def buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor = PsiElementVisitorSimple(holder) {
    el =>
      if (IntentionAvailabilityChecker.checkInspection(this, el)) {
        el match {
          case value: ScPatternDefinition if value.isSimple && !value.hasExplicitType =>
            inspect(value, value.bindings.head, value.expr, holder)
          case variable: ScVariableDefinition if variable.isSimple && !variable.hasExplicitType =>
            inspect(variable, variable.bindings.head, variable.expr, holder)
          case method: ScFunctionDefinition if method.hasAssign && !method.hasExplicitType && !method.isConstructor =>
            inspect(method, method.nameId, method.body, holder)
          case (parameter: ScParameter) & Parent(Parent(Parent(_: ScFunctionExpr))) if parameter.typeElement.isEmpty =>
            inspect(parameter, parameter.nameId, implementation = None, holder)
          case (underscore: ScUnderscoreSection) & Parent(parent) if underscore.getTextRange.getLength == 1 &&
            !parent.is[ScTypedExpression, ScFunctionDefinition, ScPatternDefinition, ScVariableDefinition] =>
            inspect(underscore, underscore, implementation = None, holder)
          case _ =>
        } 
      }
  }
}

object TypeAnnotationInspection {

  def highlightKey: HighlightDisplayKey = HighlightDisplayKey.find("TypeAnnotation")

  def getReasonForTypeAnnotationOn(element: ScalaPsiElement, implementation: Option[ScExpression]): Option[TypeAnnotationReasons] = {
    val declaration = Declaration(element)
    val location = Location(element)

    ScalaTypeAnnotationSettings(element.getProject).reasonForTypeAnnotationOn(
      declaration, location, implementation.map(Expression.apply)
    )
  }

  private def inspect(element: ScalaPsiElement,
                      anchor: PsiElement,
                      implementation: Option[ScExpression],
                      holder: ProblemsHolder): Unit = {

    getReasonForTypeAnnotationOn(element, implementation).foreach { reason =>

      val fixes = Seq(new AddTypeAnnotationQuickFix(anchor), new ModifyCodeStyleQuickFix())

      holder.registerProblem(
        anchor,
        ScalaInspectionBundle.message("type.annotation.required.for", reason.reasonToEnforceOrUse),
        reason.severity,
        fixes*
      )
    }
  }

  private class ModifyCodeStyleQuickFix extends LocalQuickFix {
    override def getName: LocalizeValue = LocalizeValue.of(ScalaInspectionBundle.message("quickfix.modify.code.style"))

    override def applyFix(project: Project, problemDescriptor: ProblemDescriptor): Unit =
      TypeAnnotationUtil.showTypeAnnotationsSettings(project)

    def generatePreview(project: Project, previewDescriptor: ProblemDescriptor): IntentionPreviewInfo =
      IntentionPreviewInfo.EMPTY
  }
}
