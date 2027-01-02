package org.jetbrains.plugins.scala.codeInsight.intention

import org.jetbrains.plugins.scala.api.ScalaFileType
import org.jetbrains.plugins.scala.api.ScalaLanguage
import consulo.language.Language
import consulo.language.editor.intention.IntentionExample
import consulo.localize.LocalizeValue
import consulo.scala.localize.ScalaIntentionLocalize
import java.util
import consulo.annotation.component.ExtensionImpl

import com.intellij.java.impl.codeInsight.intention.impl.ImplementAbstractMethodAction

//TODO: create alternative intention actions for all kinds of members: val/var/type etc...
@ExtensionImpl
class ImplementAbstractMethodIntention extends ImplementAbstractMethodAction {
  override def getId: String = "scala.ImplementAbstractMethodIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array.empty

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.implementAbstractMethodDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.implementAbstractMethodBefore(), ScalaIntentionLocalize.implementAbstractMethodAfter())
  )
}
