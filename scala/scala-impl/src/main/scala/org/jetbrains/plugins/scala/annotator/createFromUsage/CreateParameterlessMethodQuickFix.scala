package org.jetbrains.plugins.scala.annotator.createFromUsage

import consulo.localize.LocalizeValue
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.lang.psi.api.expr.ScReferenceExpression

final class CreateParameterlessMethodQuickFix(ref: ScReferenceExpression)
  extends CreateEntityQuickFix(ref, "def") {

  override val getName: LocalizeValue = LocalizeValue.of(ScalaBundle.message("create.parameterless.method.named", ref.nameId.getText))

  override protected def withRef(newRef: ScReferenceExpression): CreateEntityQuickFix =
    new CreateParameterlessMethodQuickFix(newRef)
}

final class CreateVariableQuickFix(ref: ScReferenceExpression)
  extends CreateEntityQuickFix(ref, "var") {

  override val getName: LocalizeValue = LocalizeValue.of(ScalaBundle.message("create.variable.named", ref.nameId.getText))

  override protected def withRef(newRef: ScReferenceExpression): CreateEntityQuickFix =
    new CreateVariableQuickFix(newRef)
}


final class CreateValueQuickFix(ref: ScReferenceExpression)
  extends CreateEntityQuickFix(ref, "val") {

  override val getName: LocalizeValue = LocalizeValue.of(ScalaBundle.message("create.value.named", ref.nameId.getText))

  override protected def withRef(newRef: ScReferenceExpression): CreateEntityQuickFix =
    new CreateValueQuickFix(newRef)
}


final class CreateMethodQuickFix(ref: ScReferenceExpression)
  extends CreateEntityQuickFix(ref, "def") {

  override val getName: LocalizeValue = LocalizeValue.of(ScalaBundle.message("create.method.named", ref.nameId.getText))

  override protected def withRef(newRef: ScReferenceExpression): CreateEntityQuickFix =
    new CreateMethodQuickFix(newRef)
}
