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
import org.jetbrains.plugins.scala.codeInspection.collections.FilterSetContainsInspection

@ExtensionImpl
final class FilterSetContainsIntention extends OperationOnCollectionSimplificationBasedIntention(
  ScalaBundle.message("family.name.filter.set.contains"),
  FilterSetContainsInspection
) {
  override def getId: String = "scala.FilterSetContainsIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupCollections())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.filterSetContainsDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.filterSetContainsBefore(), ScalaIntentionLocalize.filterSetContainsAfter())
  )
}
