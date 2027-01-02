package org.jetbrains.plugins.scala.codeInsight.intention.collections

import org.jetbrains.plugins.scala.api.ScalaFileType
import org.jetbrains.plugins.scala.api.ScalaLanguage
import consulo.language.Language
import consulo.language.editor.intention.IntentionExample
import consulo.localize.LocalizeValue
import consulo.scala.localize.ScalaIntentionLocalize
import java.util
import consulo.annotation.component.ExtensionImpl

import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.codeInsight.intention.OperationOnCollectionSimplificationBasedIntention
import org.jetbrains.plugins.scala.codeInspection.collections.SomeToOptionInspection

@ExtensionImpl
final class SomeToOptionIntention extends OperationOnCollectionSimplificationBasedIntention(
  ScalaBundle.message("family.name.some.to.option"),
  SomeToOptionInspection
) {
  override def getId: String = "scala.SomeToOptionIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupCollections())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.someToOptionDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.someToOptionBefore(), ScalaIntentionLocalize.someToOptionAfter())
  )
}
