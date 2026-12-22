package org.jetbrains.plugins.scala.lang.refactoring.ui

import consulo.language.editor.refactoring.ui.ComboBoxVisibilityPanel
import consulo.localize.LocalizeValue
import consulo.ui.annotation.RequiredUIAccess
import org.jetbrains.plugins.scala.lang.refactoring.ui.ScalaComboBoxVisibilityPanel._

class ScalaComboBoxVisibilityPanel @RequiredUIAccess()(additional: String*)
        extends ComboBoxVisibilityPanel[String](options(additional), names(additional))

object ScalaComboBoxVisibilityPanel {
  private def modifiers(additional: Seq[String]) =
    (Seq("private[this]", "private", "protected[this]", "protected") ++ additional.diff(Seq("", "public"))).sorted.distinct

  def options(additional: Seq[String]): Array[String] = (modifiers(additional) :+ "").toArray
  def names(additional: Seq[String]): Array[LocalizeValue] = (modifiers(additional) :+ "public").map(name => LocalizeValue.of(name)).toArray
}
