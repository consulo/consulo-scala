package org.jetbrains.plugins.scala.annotator.quickfix

import consulo.language.editor.inspection.LocalQuickFix
import consulo.language.editor.inspection.ProblemDescriptor
import consulo.localize.LocalizeValue
import consulo.language.editor.inspection.FileModifier
import consulo.project.Project
import consulo.language.psi.PsiFile
import consulo.language.psi.util.PsiTreeUtil
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.lang.psi.api.expr.ScExpression
import org.jetbrains.plugins.scala.lang.psi.api.toplevel.typedef.ScClass
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory.createExpressionFromText
import org.jetbrains.plugins.scala.lang.psi.types.{Context, ScTypeExt}
import org.jetbrains.plugins.scala.lang.psi.types.api.ParameterizedType
import org.jetbrains.plugins.scala.lang.psi.types.result.TypeResult

final class WrapInOptionQuickFix(expr: ScExpression, expectedType: TypeResult, exprType: TypeResult) extends LocalQuickFix {

  override def getName: LocalizeValue = LocalizeValue.of(ScalaBundle.message("wrap.in.option.hint"))

  override def isAvailable(descriptor: ProblemDescriptor): Boolean = {
    implicit val context: Context = Context(expr)

    WrapInOptionQuickFix.isAvailable(expectedType, exprType)
  }

  override def applyFix(project: Project, descriptor: ProblemDescriptor): Unit =
    if (expr.isValid) {
      val newText = "Option(" + expr.getText + ")"
      expr.replaceExpression(createExpressionFromText(newText, expr)(using expr.getManager), removeParenthesis = true)
    }

  override def startInWriteAction(): Boolean = true

  override def getFileModifierForPreview(target: PsiFile): FileModifier =
    new WrapInOptionQuickFix(PsiTreeUtil.findSameElementInCopy(expr, target), expectedType, exprType)
}

object WrapInOptionQuickFix {

  def isAvailable(expectedType: TypeResult, exprType: TypeResult)(implicit context: Context): Boolean = {
    var result = false
    for {
      scType <- exprType
      expectedType <- expectedType
    } {
      expectedType match {
        case ParameterizedType(des, Seq(typeArg)) =>
          des.extractClass match {
            case Some(scClass: ScClass)
              if scClass.qualifiedName == "scala.Option" && scType.conforms(typeArg) => result = true
            case _ =>
          }
        case _ =>
      }
    }
    result
  }
}
