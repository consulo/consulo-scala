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

import consulo.codeEditor.Editor
import consulo.application.dumb.DumbAware
import consulo.language.psi.PsiElement
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.codeInsight.intention.elementAndTouchingPrevElement
import org.jetbrains.plugins.scala.extensions._
import org.jetbrains.plugins.scala.lang.lexer.ScalaTokenTypes
import org.jetbrains.plugins.scala.lang.psi.api.expr.ScFor
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory._
import org.jetbrains.plugins.scala.project.ProjectContext
import org.jetbrains.plugins.scala.util.IntentionAvailabilityChecker

@ExtensionImpl
class ConvertToCurlyBracesIntention extends ElementIntentionTool with DumbAware {
  override def getId: String = "scala.ConvertToCurlyBracesIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupForComprehension())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.convertToCurlyBracesDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.convertToCurlyBracesBefore(), ScalaIntentionLocalize.convertToCurlyBracesAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaBundle.message("family.name.convert.to.curly.braces"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (isAvailable(context.editor, element)) getName else null

  private def isAvailable(editor: Editor, element: PsiElement): Boolean = {
    elementAndTouchingPrevElement(editor, element).exists {
      case e @ Parent(_: ScFor) =>
        List(ScalaTokenTypes.tLPARENTHESIS, ScalaTokenTypes.tRPARENTHESIS).contains(e.getNode.getElementType) &&
          IntentionAvailabilityChecker.checkIntention(this, element)
      case _ => false
    }
  }

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    val project = context.project
    val editor = context.editor
    implicit val ctx: ProjectContext = project

    val statement = elementAndTouchingPrevElement(editor, element)
      .collectFirst { case Parent(f: ScFor) => f }
      .head
    val block = createElementFromText[PsiElement]("{}", element)

    for (lParen <- statement.findFirstChildByType(ScalaTokenTypes.tLPARENTHESIS)) {
      val lBrace = lParen.replace(block.getFirstChild)
      statement.addAfter(createNewLine(), lBrace)
    }

    for (rParen <- statement.findFirstChildByType(ScalaTokenTypes.tRPARENTHESIS)) {
      val rBrace = rParen.replace(block.getLastChild)
      statement.addBefore(createNewLine(), rBrace)
    }

    for (enumerators <- statement.enumerators;
         semi <- enumerators.findChildrenByType(ScalaTokenTypes.tSEMICOLON)) {
      semi.replace(createNewLine())
    }
  }
}
