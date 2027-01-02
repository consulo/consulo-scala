package org.jetbrains.plugins.scala.codeInsight.intention.expression

import consulo.codeEditor.Editor
import consulo.project.Project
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
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.actions.MakeExplicitAction
import org.jetbrains.plugins.scala.extensions.{IteratorExt, ObjectExt, PsiElementExt}
import org.jetbrains.plugins.scala.lang.psi.api.expr.{ScBlock, ScExpression}
import org.jetbrains.plugins.scala.lang.psi.api.statements.ScFunction

@ExtensionImpl
class MakeImplicitConversionExplicit extends ElementIntentionTool {
  import MakeImplicitConversionExplicit._

  override def getId: String = "scala.MakeImplicitConversionExplicit"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupExpressions())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.makeImplicitConversionExplicitDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.makeImplicitConversionExplicitBefore(), ScalaIntentionLocalize.makeImplicitConversionExplicitAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaBundle.message("family.name.make.implicit.conversion.explicit"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (isAvailable(element)) getName else null

  private def isAvailable(element: PsiElement): Boolean =
    findImplicitElement(element).isDefined

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit =
    makeExplicit(element)(using context.project, context.editor)
}

object MakeImplicitConversionExplicit {
  def makeExplicit(element: PsiElement)
                  (implicit project: Project, editor: Editor): Unit = for {
    (expression, function) <- findImplicitElement(element)

    importStatically = expression.implicitConversions(fromUnderscore = true).contains(function)
  } MakeExplicitAction.replaceWithExplicit(expression, function, importStatically)

  private def findImplicitElement(element: PsiElement) = for {
    parent <- element.withParentsInFile.takeWhile(!_.is[ScBlock]).findByType[ScExpression]
    if parent.isValid

    function <- parent.implicitElement(fromUnderscore = true)
    if function.is[ScFunction]
  } yield (parent, function.asInstanceOf[ScFunction])

}