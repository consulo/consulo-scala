package org.jetbrains.plugins.scala.codeInsight.intention.expression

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
import org.jetbrains.plugins.scala.codeInspection.ScalaInspectionBundle
import org.jetbrains.plugins.scala.codeInspection.collections.{`scalaOption`, literal}
import org.jetbrains.plugins.scala.extensions.{IterableOnceExt, ObjectExt, PsiElementExt}
import org.jetbrains.plugins.scala.lang.psi.api.expr.{ScBlock, ScMethodCall}
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory

@ExtensionImpl
class OptionWithLiteralToSomeIntention extends ElementIntentionTool  {
  import OptionWithLiteralToSomeIntention._

  override def getId: String = "scala.OptionWithLiteralToSomeIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupCollections())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.optionWithLiteralToSomeDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.optionWithLiteralToSomeBefore(), ScalaIntentionLocalize.optionWithLiteralToSomeAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(familyName)

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (isAvailable(element)) LocalizeValue.of(ScalaInspectionBundle.message("replace.with.some")) else null

  private def isAvailable(element: PsiElement): Boolean = element match {
    case OptionLiteral(_, _) => true
    case _ => false
  }

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    val project = context.project
    element match {
      case OptionLiteral(opt, constant) =>
        val newExpr = ScalaPsiElementFactory.createExpressionFromText(s"Some($constant)", element)(using project)
        opt.replaceExpression(newExpr, removeParenthesis = true)
      case _ =>
    }
  }
}

object OptionWithLiteralToSomeIntention {

  val familyName: String = ScalaInspectionBundle.message("replace.option.with.some")

  private object OptionLiteral {
    def unapply(element: PsiElement): Option[(ScMethodCall, String)] =  {
      element.withParentsInFile.takeWhile(!_.is[ScBlock]).findByType[ScMethodCall].collect {
        case opt @ `scalaOption`(literal(constant)) if constant != "null" => (opt, constant)
      }
    }
  }
}
