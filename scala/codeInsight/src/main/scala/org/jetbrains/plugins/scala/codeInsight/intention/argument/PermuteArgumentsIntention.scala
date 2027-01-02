package org.jetbrains.plugins.scala
package codeInsight
package intention
package argument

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
import consulo.project.Project
import consulo.language.psi.PsiElement
import org.jetbrains.plugins.scala.codeInsight.messages.ScalaCodeInsightBundle
import org.jetbrains.plugins.scala.extensions.{IteratorExt, ObjectExt, PsiElementExt}
import org.jetbrains.plugins.scala.lang.psi.api.expr.{ScArgumentExprList, ScBlock, ScExpression}

import scala.annotation.tailrec

/**
  * Jason Zaugg
  */
@ExtensionImpl
final class PermuteArgumentsIntention extends ElementIntentionTool {
  import PermuteArgumentsIntention._

  override def getId: String = "scala.PermuteArgumentsIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupArgumentConversion())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.permuteArgumentsDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.permuteArgumentsBefore(), ScalaIntentionLocalize.permuteArgumentsAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaCodeInsightBundle.message("family.name.permute.arguments"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (isAvailable(context.project, context.editor, element)) LocalizeValue.of(ScalaCodeInsightBundle.message("permute.arguments.to.match.the.parameter.declaration.order")) else null

  private def isAvailable(project: Project, editor: Editor, element: PsiElement): Boolean =
    check(project, editor, element).isDefined

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    val project = context.project
    val editor = context.editor
    if (!element.isValid) return
    check(project, editor, element).foreach(_.apply())
  }
}

object PermuteArgumentsIntention {

  private def check(project: Project, editor: Editor, element: PsiElement): Option[() => Unit] = {
    val argList = element.withParentsInFile.takeWhile(!_.is[ScBlock]).findByType[ScArgumentExprList].orNull

    if (argList == null)
      return None

    val argExprs = argList.exprs

    val newArgsExprs = argList.matchedParameters.sortBy {
      case (expr, p) => (p.index, expr.getTextRange.getStartOffset)
    }.flatMap {
      case (expr, p) => argOrNamedArg(expr)
    }

    if (newArgsExprs.size != argExprs.size || newArgsExprs == argExprs)
      return None

    Some(() => argExprs.zip(newArgsExprs).foreach {
      case (arg, newArg) => arg.replace(newArg.copy)
    })
  }

  @tailrec
  private def argOrNamedArg(expr: ScExpression): Option[ScExpression] = expr.getContext match {
    case argList: ScArgumentExprList => Some(expr)
    case context: ScExpression => argOrNamedArg(context)
    case _ => None
  }
}
