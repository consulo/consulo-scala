package org.jetbrains.plugins.scala.codeInsight.intention.types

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

import consulo.application.dumb.DumbAware
import consulo.language.psi.PsiElement
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.codeInspection.quickfix.ConvertFromInfixTypeQuickFix
import org.jetbrains.plugins.scala.extensions._
import org.jetbrains.plugins.scala.lang.psi.api.base.ScStableCodeReference
import org.jetbrains.plugins.scala.lang.psi.api.base.types.ScInfixTypeElement

/** Converts type element `(A @@ B)` to `@@[A, B]` */
@ExtensionImpl
class ConvertFromInfixIntention extends ElementIntentionTool with DumbAware {
  override def getId: String = "scala.ConvertFromInfixIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupType())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.convertFromInfixDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.convertFromInfixBefore(), ScalaIntentionLocalize.convertFromInfixAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaBundle.message("family.name.use.prefix.type.syntax"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (isAvailable(element)) getName else null

  private def isAvailable(element: PsiElement): Boolean = {
    element match {
      case Parent((_: ScStableCodeReference) & Parent(Parent(_: ScInfixTypeElement))) => true
      case _ => false
    }
  }

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    val infixTypeElement = Option(element).filter(_.isValid)
      .flatMap(_.parentOfType(classOf[ScInfixTypeElement], strict = false))
      .getOrElse(return)

    ConvertFromInfixTypeQuickFix.applyFix(infixTypeElement)
  }
}
