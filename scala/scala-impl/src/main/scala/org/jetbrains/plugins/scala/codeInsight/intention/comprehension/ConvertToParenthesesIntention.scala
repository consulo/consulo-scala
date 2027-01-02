package org.jetbrains.plugins.scala.codeInsight.intention.comprehension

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
import consulo.language.ast.TokenType
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.codeInsight.intention.comprehension.ConvertToParenthesesIntention._
import org.jetbrains.plugins.scala.extensions._
import org.jetbrains.plugins.scala.lang.lexer.ScalaTokenTypes
import org.jetbrains.plugins.scala.lang.psi.ScalaPsiUtil
import org.jetbrains.plugins.scala.lang.psi.api.expr.ScFor
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory
import org.jetbrains.plugins.scala.util.IntentionAvailabilityChecker

object ConvertToParenthesesIntention {
  val FamilyName: String = ScalaBundle.message("intention.for.comprehension.convert.to.parentheses")
}

@ExtensionImpl
class ConvertToParenthesesIntention extends ElementIntentionTool with DumbAware {
  override def getId: String = "scala.ConvertToParenthesesIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupForComprehension())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.convertToParenthesesDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.convertToParenthesesBefore(), ScalaIntentionLocalize.convertToParenthesesAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(FamilyName)

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (isAvailable(element)) getName else null

  private def isAvailable(element: PsiElement): Boolean = {
    element match {
      case e @ Parent(_: ScFor) =>
        List(ScalaTokenTypes.tLBRACE, ScalaTokenTypes.tRBRACE).contains(e.getNode.getElementType) && 
          IntentionAvailabilityChecker.checkIntention(this, element)
      case _ => false
    }
  }

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    val statement = element.getParent.asInstanceOf[ScFor]
    ScalaPsiUtil.replaceBracesWithParentheses(statement)

    val manager = statement.getManager
    for (enumerators <- statement.enumerators;
         cr <- enumerators.findChildrenByType(TokenType.WHITE_SPACE) if cr.textContains('\n')) {
      cr.replace(ScalaPsiElementFactory.createSemicolon(using manager))
    }

    for (cr <- statement.findChildrenByType(TokenType.WHITE_SPACE) if cr.textContains('\n')) {
      cr.delete()
    }
  }
}
