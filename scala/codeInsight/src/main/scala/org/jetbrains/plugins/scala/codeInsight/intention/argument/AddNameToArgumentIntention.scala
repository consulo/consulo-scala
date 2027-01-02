package org.jetbrains.plugins.scala
package codeInsight
package intention
package argument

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

import consulo.language.psi.PsiElement
import org.jetbrains.plugins.scala.codeInsight.messages.ScalaCodeInsightBundle

/**
 * Jason Zaugg
 */
@ExtensionImpl
final class AddNameToArgumentIntention extends ElementIntentionTool {
  override def getId: String = "scala.AddNameToArgumentIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupArgumentConversion())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.addNameToArgumentDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.addNameToArgumentBefore(), ScalaIntentionLocalize.addNameToArgumentAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaCodeInsightBundle.message("family.name.use.named.arguments"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (isAvailable(element)) LocalizeValue.of(ScalaCodeInsightBundle.message("use.named.arguments.for.current.and.subsequent.arguments")) else null

  private def isAvailable(element: PsiElement): Boolean =
    addNameToArgumentsFix(element, onlyBoolean = false).isDefined

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    if (!element.isValid) return
    addNameToArgumentsFix(element, onlyBoolean = false).foreach(_.apply())
  }
}
