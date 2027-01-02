package org.jetbrains.plugins.scala.annotator

import consulo.language.editor.inspection.LocalQuickFix
import consulo.annotation.component.{ComponentScope, ExtensionAPI}
import org.jetbrains.plugins.scala.ExtensionPointDeclaration
import org.jetbrains.plugins.scala.lang.psi.api.base.ScReference

@ExtensionAPI(ComponentScope.APPLICATION)
abstract class UnresolvedReferenceFixProvider {
  def fixesFor(reference: ScReference): Seq[LocalQuickFix]
}

object UnresolvedReferenceFixProvider
  extends ExtensionPointDeclaration[UnresolvedReferenceFixProvider]("org.intellij.scala.unresolvedReferenceFixProvider") {

  def fixesFor(reference: ScReference): Seq[LocalQuickFix] =
    implementations.flatMap {
      _.fixesFor(reference)
    }
}
