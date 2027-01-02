package org.jetbrains.plugins.scala.codeInsight.intention

import consulo.language.editor.intention.ElementIntentionTool
import consulo.language.editor.intention.IntentionContext
import consulo.localize.LocalizeValue

import org.jetbrains.plugins.scala.codeInspection.PsiUpdateFix
import consulo.language.psi.PsiElement
import org.jetbrains.annotations.Nls
import org.jetbrains.plugins.scala.codeInspection.collections.{Simplification, SimplificationType}
import org.jetbrains.plugins.scala.extensions.{ObjectExt, PsiElementExt}
import org.jetbrains.plugins.scala.lang.psi.api.expr.{ScBlockExpr, ScExpression}

abstract class SimplificationBasedIntention(
  @Nls familyName: String,
  simplificationType: SimplificationType,
  quickFix: Simplification => PsiUpdateFix[?]
) extends ElementIntentionTool {
  override def getName: LocalizeValue = LocalizeValue.of(familyName)

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (simplification(element).isDefined) getName else null

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit =
    simplification(element).foreach { simplification =>
      val fix = quickFix(simplification)
      fix.applyFix(context.project, context.createDescriptor(fix))
    }

  private def simplification(element: PsiElement): Option[Simplification] =
    element.withParentsInFile.takeWhile(!_.is[ScBlockExpr]).flatMap {
      case e: ScExpression => simplificationType.getSimplification(e)
      case _ => None
    }.nextOption()
}
