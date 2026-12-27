package org.jetbrains.plugins.scala.settings

import org.jetbrains.plugins.scala.lang.formatting.settings.ScalaCodeStyle
import org.jetbrains.plugins.scala.lang.refactoring.ScalaNamesValidator.isIdentifier

object ScalaProjectSettingsUtil {
  /**
   * @param checkPlaceholder whether it may end with placeholders, as in `java.util._` or `scala.collection._._`
   */
  def isValidPackage(packageName: String, checkPlaceholder: Boolean = true): Boolean = {
    val parts = packageName.split("\\.", -1)
    val names = if (checkPlaceholder) parts.reverse.dropWhile(_ == "_") else parts
    names.nonEmpty && names.forall(isIdentifier(_))
  }

  /**
   * A class or everything in a package, see [[org.jetbrains.plugins.scala.lang.formatting.settings.ScalaCodeStyleSettings]].
   */
  def isValidPattern(pattern: String): Boolean = {
    val name = pattern.stripPrefix(ScalaCodeStyle.EXCLUDE_PREFIX)
    name.contains(".") && isValidPackage(name)
  }
}
