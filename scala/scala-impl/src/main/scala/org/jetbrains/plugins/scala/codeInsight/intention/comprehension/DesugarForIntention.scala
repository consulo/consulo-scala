package org.jetbrains.plugins.scala.codeInsight.intention.comprehension

import org.jetbrains.plugins.scala.api.ScalaFileType
import org.jetbrains.plugins.scala.api.ScalaLanguage
import consulo.language.Language
import consulo.language.editor.intention.IntentionExample
import consulo.localize.LocalizeValue
import consulo.scala.localize.ScalaIntentionLocalize
import java.util
import consulo.annotation.component.ExtensionImpl

import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.codeInsight.intention.AbstractIntention
import org.jetbrains.plugins.scala.extensions._
import org.jetbrains.plugins.scala.lang.psi.api.expr.ScFor

@ExtensionImpl
class DesugarForIntention extends AbstractIntention(ScalaBundle.message("desugar.for.comprehension"), ScalaBundle.message("family.name.convert.to.desugared.expression"))(
  (_, _) => {
    case Parent(statement: ScFor) => statement.desugared(forDisplay = true).foreach { desugared =>
      statement.replace(desugared)
    }
  }
) {
  override def getId: String = "scala.DesugarForIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupForComprehension())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.desugarForDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.desugarForBefore(), ScalaIntentionLocalize.desugarForAfter())
  )
}
