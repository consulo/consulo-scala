package org.jetbrains.plugins.scala.codeInsight.intention.types

import org.jetbrains.plugins.scala.api.ScalaFileType
import org.jetbrains.plugins.scala.api.ScalaLanguage
import consulo.language.Language
import consulo.language.editor.intention.IntentionExample
import consulo.scala.localize.ScalaIntentionLocalize
import java.util
import consulo.annotation.component.ExtensionImpl

import consulo.localize.LocalizeValue
import consulo.codeEditor.Editor
import org.jetbrains.plugins.scala.ScalaBundle.message
import org.jetbrains.plugins.scala.lang.psi.api.base.patterns._
import org.jetbrains.plugins.scala.lang.psi.api.base.types.ScTypeElement
import org.jetbrains.plugins.scala.lang.psi.api.expr.ScUnderscoreSection
import org.jetbrains.plugins.scala.lang.psi.api.statements._
import org.jetbrains.plugins.scala.lang.psi.api.statements.params.ScParameter

@ExtensionImpl
class ToggleTypeAnnotation extends AbstractTypeAnnotationIntention {
  import ToggleTypeAnnotation._

  override def getId: String = "scala.ToggleTypeAnnotation"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupType())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.toggleTypeAnnotationDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.toggleTypeAnnotationBefore(), ScalaIntentionLocalize.toggleTypeAnnotationAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(FamilyName)

  override protected def descriptionStrategy(setText: LocalizeValue => Unit): Strategy = new Strategy {

    override def functionWithoutType(function: ScFunctionDefinition): Boolean = {
      setText(LocalizeValue.of(message("intention.type.annotation.function.add.text")))

      true
    }

    override def functionWithType(function: ScFunctionDefinition,
                                  typeElement: ScTypeElement): Boolean = {
      setText(LocalizeValue.of(message("intention.type.annotation.function.remove.text")))

      true
    }

    override def valueWithoutType(value: ScPatternDefinition): Boolean = {
      setText(LocalizeValue.of(message("intention.type.annotation.value.add.text")))

      true
    }

    override def valueWithType(value: ScPatternDefinition,
                               typeElement: ScTypeElement): Boolean = {
      setText(LocalizeValue.of(message("intention.type.annotation.value.remove.text")))

      true
    }

    override def variableWithoutType(variable: ScVariableDefinition): Boolean = {
      setText(LocalizeValue.of(message("intention.type.annotation.variable.add.text")))

      true
    }

    override def variableWithType(variable: ScVariableDefinition,
                                  typeElement: ScTypeElement): Boolean = {
      setText(LocalizeValue.of(message("intention.type.annotation.variable.remove.text")))

      true
    }

    override def patternWithoutType(pattern: ScPattern): Boolean = {
      setText(LocalizeValue.of(message("intention.type.annotation.pattern.add.text")))

      true
    }

    override def patternWithType(pattern: ScTypedPatternLike): Boolean = {
      setText(LocalizeValue.of(message("intention.type.annotation.pattern.remove.text")))

      true
    }

    override def parameterWithoutType(param: ScParameter): Boolean = {
      setText(LocalizeValue.of(message("intention.type.annotation.parameter.add.text")))

      true
    }

    override def parameterWithType(param: ScParameter): Boolean = {
      setText(LocalizeValue.of(message("intention.type.annotation.parameter.remove.text")))

      true
    }

    override def underscoreSectionWithoutType(underscore: ScUnderscoreSection): Boolean ={
      setText(LocalizeValue.of(message("intention.type.annotation.underscore.add.text")))

      true
    }

    override def underscoreSectionWithType(underscore: ScUnderscoreSection): Boolean = {
      setText(LocalizeValue.of(message("intention.type.annotation.underscore.remove.text")))

      true
    }
  }

  override protected def invocationStrategy(maybeEditor: Option[Editor]): Strategy =
    new AddOrRemoveStrategy(maybeEditor)
}

object ToggleTypeAnnotation {
  private[types] val FamilyName: String =
    message("intention.type.annotation.toggle.family")
}
