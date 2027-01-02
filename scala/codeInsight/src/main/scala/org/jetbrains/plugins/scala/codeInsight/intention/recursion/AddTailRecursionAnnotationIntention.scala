package org.jetbrains.plugins.scala
package codeInsight
package intention
package recursion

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
import org.jetbrains.plugins.scala.annotator.FunctionAnnotator
import org.jetbrains.plugins.scala.codeInsight.messages.ScalaCodeInsightBundle
import org.jetbrains.plugins.scala.lang.psi.api.statements._

@ExtensionImpl
final class AddTailRecursionAnnotationIntention extends ElementIntentionTool {
  import AddTailRecursionAnnotationIntention._

  override def getId: String = "scala.AddTailRecursionAnnotationIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupRecursion())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.addTailRecursionAnnotationDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.addTailRecursionAnnotationBefore(), ScalaIntentionLocalize.addTailRecursionAnnotationAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaCodeInsightBundle.message("family.name.recursion"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (isAvailable(element)) LocalizeValue.of(ScalaCodeInsightBundle.message("no.tailrec.annotation.fix")) else null

  private def isAvailable(element: PsiElement): Boolean =
    CanBeTailRecursive.unapply(element).isDefined

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit =
    element.getParent match {
      case function: ScFunctionDefinition => addTailRecursionAnnotation(function)
    }
}

object AddTailRecursionAnnotationIntention {

  import FunctionAnnotator._

  object CanBeTailRecursive {

    def unapply(element: PsiElement): Option[ScFunctionDefinition] = element.getParent match {
      case function: ScFunctionDefinition if function.nameId == element &&
        findTailRecursionAnnotation(function).isEmpty &&
        function.recursiveReferencesGrouped.tailRecursionOnly => Some(function)
      case _ => None
    }
  }

  def addTailRecursionAnnotation(function: ScFunctionDefinition): Unit = {
    function.addAnnotation(TailrecAnnotationFQN)
  }
}
