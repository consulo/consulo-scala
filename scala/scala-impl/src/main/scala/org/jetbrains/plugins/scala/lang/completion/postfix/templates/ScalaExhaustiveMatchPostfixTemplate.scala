package org.jetbrains.plugins.scala.lang.completion.postfix.templates

import consulo.language.editor.template.TemplateManager
import consulo.language.editor.postfixTemplate.PostfixTemplate
import consulo.language.editor.refactoring.postfixTemplate.StringBasedPostfixTemplate
import consulo.document.Document
import consulo.codeEditor.Editor
import consulo.application.dumb.DumbAware
import consulo.project.Project
import consulo.document.util.TextRange
import consulo.language.psi.util.PsiTreeUtil
import consulo.language.psi.{PsiComment, PsiElement, PsiFile}
import org.jetbrains.plugins.scala.extensions.{ObjectExt, PsiFileExt}
import org.jetbrains.plugins.scala.lang.completion.ScalaKeyword
import org.jetbrains.plugins.scala.lang.completion.clauses.{ClauseCompletionParameters, ExhaustiveMatchCompletionContributor, PatternGenerationStrategy}
import org.jetbrains.plugins.scala.lang.psi.api.expr.{ScBlock, ScExpression, ScFunctionExpr, ScMatch}
import org.jetbrains.plugins.scala.lang.psi.types.{Context, TypePresentationContext}
import org.jetbrains.plugins.scala.lang.psi.types.result.Typeable
import org.jetbrains.plugins.scala.lang.surroundWith.surrounders.expression.ScalaPsiElementExt

/**
 * @see [[ScalaMatchPostfixTemplate]]
 */
final class ScalaExhaustiveMatchPostfixTemplate(
  alias: String = ScalaExhaustiveMatchPostfixTemplate.exhaustiveAlias
) extends PostfixTemplate(
  null,
  alias,
  s"${StringBasedPostfixTemplate.EXPR} ${ScalaExhaustiveMatchPostfixTemplate.alias} ${ScalaExhaustiveMatchPostfixTemplate.exhaustiveAlias}",
  null
) with DumbAware {

  import ScalaExhaustiveMatchPostfixTemplate._

  override def isApplicable(context: PsiElement,
                            document: Document,
                            offset: Int): Boolean =
    topMostStrategy(context).isDefined

  override def expand(context: PsiElement, editor: Editor): Unit =
    for {
      (expression, strategy) <- topMostStrategy(context)
    } expandForStrategy(expression, strategy)(using context.getProject, editor)

  override def isEditable: Boolean = false
}

object ScalaExhaustiveMatchPostfixTemplate {

  private[postfix] def alias = ScalaKeyword.MATCH

  private[postfix] def exhaustiveAlias = ExhaustiveMatchCompletionContributor.Exhaustive

  private def topMostStrategy(context: PsiElement): Option[(ScExpression, PatternGenerationStrategy)] =
    if (context.is[PsiComment]) None
    else PsiTreeUtil.getNonStrictParentOfType(context, classOf[ScExpression]) match {
      case null |
           _: ScBlock |
           _: ScFunctionExpr => None
      case expression =>
        implicit val parameters: ClauseCompletionParameters = ClauseCompletionParameters(expression, expression.getContainingFile.getResolveScope)
        implicit val tpc: TypePresentationContext = TypePresentationContext(context)
        implicit val elementContext: Context = Context(context)

        expression match {
          case Typeable(PatternGenerationStrategy(strategy)) => Some(expression, strategy)
          case _ => None
        }
    }

  private def expandForStrategy(expression: ScExpression,
                                strategy: PatternGenerationStrategy)
                               (implicit project: Project, editor: Editor): Unit = {
    val file = expression.getContainingFile
    val (components, clausesText) = strategy.createClauses()
    val expressionText = expression.getText

    removeRange(expression.getTextRange)
    startTemplate(expressionText, clausesText)

    for (statement <- findMatchStatementAtCaret(file)) {
      if (file.useIndentationBasedSyntax) {
        statement.toIndentationBasedSyntax
      }

      strategy.adjustTypes(components, statement.clauses)
    }
  }


  private def removeRange(range: TextRange)
                               (implicit editor: Editor): Unit =
    editor.getDocument.deleteString(range.getStartOffset, range.getEndOffset)

  private def startTemplate(expressionText: String, clausesText: String)
                                 (implicit project: Project, editor: Editor): Unit = {
    val templateString = s"$expressionText $clausesText"

    val manager = TemplateManager.getInstance(project)
    val template = manager.createTemplate("", "", templateString)
    template.setToReformat(true)
    manager.startTemplate(editor, template)
  }

  private def findMatchStatementAtCaret(file: PsiFile)
                                             (implicit editor: Editor) =
    file.findElementAt(editor.getCaretModel.getOffset - 1) match {
      case null => None
      case element => Option(PsiTreeUtil.getContextOfType(element, classOf[ScMatch]))
    }
}