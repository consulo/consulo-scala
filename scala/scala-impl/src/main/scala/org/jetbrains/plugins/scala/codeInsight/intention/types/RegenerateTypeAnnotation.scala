package org.jetbrains.plugins.scala.codeInsight.intention.types

import consulo.language.editor.intention.IntentionContext
import org.jetbrains.plugins.scala.api.ScalaFileType
import org.jetbrains.plugins.scala.api.ScalaLanguage
import consulo.language.Language
import consulo.language.editor.intention.IntentionExample
import consulo.scala.localize.ScalaIntentionLocalize
import java.util
import consulo.annotation.component.ExtensionImpl

import consulo.localize.LocalizeValue
import consulo.codeEditor.Editor
import consulo.language.psi.PsiElement
import org.jetbrains.plugins.scala.ScalaBundle.message
import org.jetbrains.plugins.scala.lang.psi.api.base.types.ScTypeElement
import org.jetbrains.plugins.scala.lang.psi.api.statements._

/**
  * Markus.Hauck, 18.05.2016
  */
@ExtensionImpl
class RegenerateTypeAnnotation extends AbstractTypeAnnotationIntention {
  import RegenerateTypeAnnotation._

  override def getId: String = "scala.RegenerateTypeAnnotation"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupType())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.regenerateTypeAnnotationDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.regenerateTypeAnnotationBefore(), ScalaIntentionLocalize.regenerateTypeAnnotationAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(FamilyName)

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (getTypeAnnotation(element)) super.getFixName(context, element) else null

  override protected def descriptionStrategy(setText: LocalizeValue => Unit): Strategy = new Strategy {

    override def functionWithType(function: ScFunctionDefinition,
                                  typeElement: ScTypeElement): Boolean = {
      setText(LocalizeValue.of(message("intention.type.annotation.function.regenerate.text")))

      true
    }

    override def variableWithType(variable: ScVariableDefinition,
                                  typeElement: ScTypeElement): Boolean = {
      setText(LocalizeValue.of(message("intention.type.annotation.variable.regenerate.text")))

      true
    }

    override def valueWithType(value: ScPatternDefinition,
                               typeElement: ScTypeElement): Boolean = {
      setText(LocalizeValue.of(message("intention.type.annotation.value.regenerate.text")))

      true
    }
  }

  override protected def invocationStrategy(maybeEditor: Option[Editor]): Strategy = new Strategy {
    private val strategy = new AddOrRemoveStrategy(maybeEditor)

    override def functionWithType(function: ScFunctionDefinition,
                                  typeElement: ScTypeElement): Boolean = {
      strategy.functionWithType(function, typeElement)
      strategy.functionWithoutType(function)

      true
    }

    override def variableWithType(variable: ScVariableDefinition,
                                  typeElement: ScTypeElement): Boolean = {
      strategy.variableWithType(variable, typeElement)
      strategy.variableWithoutType(variable)

      true
    }

    override def valueWithType(value: ScPatternDefinition,
                               typeElement: ScTypeElement): Boolean = {
      strategy.valueWithType(value, typeElement)
      strategy.valueWithoutType(value)

      true
    }
  }
}

object RegenerateTypeAnnotation {
  private[types] val FamilyName: String =
    message("intention.type.annotation.regen.family")

  private def getTypeAnnotation(element: PsiElement): Boolean = {
    import AbstractTypeAnnotationIntention._

    def parents = functionParent(element).flatMap(_.returnTypeElement) ++
      (valueParent(element) ++ variableParent(element)).flatMap(_.typeElement)

    element != null && parents.nonEmpty
  }
}
