package org.jetbrains.plugins.scala.lang.macros.expansion

import consulo.language.editor.inspection.LocalQuickFix
import org.jetbrains.annotations.NonNls

abstract class ScalaMetaIntentionAction extends LocalQuickFix {
  override def startInWriteAction(): Boolean = true
}
