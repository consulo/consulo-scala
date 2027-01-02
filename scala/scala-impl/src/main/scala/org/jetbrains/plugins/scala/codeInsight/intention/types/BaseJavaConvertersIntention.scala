package org.jetbrains.plugins.scala.codeInsight.intention.types

import consulo.language.editor.intention.ElementIntentionTool
import consulo.language.editor.intention.IntentionContext
import consulo.localize.LocalizeValue
import consulo.language.editor.intention.preview.IntentionPreviewUtils
import consulo.project.Project
import consulo.language.impl.psi.CodeEditUtil
import consulo.language.psi.scope.GlobalSearchScope
import consulo.language.psi.util.PsiTreeUtil
import com.intellij.java.language.psi.PsiClass
import consulo.language.psi.PsiElement
import org.jetbrains.plugins.scala.extensions._
import org.jetbrains.plugins.scala.lang.psi.ScImportsHolder
import org.jetbrains.plugins.scala.lang.psi.api.expr.{MethodInvocation, ScBlock, ScBlockExpr, ScExpression, ScGenericCall, ScNewTemplateDefinition, ScParenthesisedExpr, ScReferenceExpression, ScSugarCallExpr}
import org.jetbrains.plugins.scala.lang.psi.api.toplevel.ScPackaging
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory.createExpressionFromText
import org.jetbrains.plugins.scala.lang.psi.types.{Context, ScTypeExt}
import org.jetbrains.plugins.scala.lang.psi.types.result.TypeResult
import org.jetbrains.plugins.scala.project._
import org.jetbrains.plugins.scala.api.project._
import org.jetbrains.plugins.scala.rt.project._
import org.jetbrains.plugins.scala.shared.project._

import scala.annotation.tailrec

abstract class BaseJavaConvertersIntention(methodName: String) extends ElementIntentionTool {

  def targetCollections(project: Project, scope: GlobalSearchScope): Set[PsiClass]

  val alreadyConvertedPrefixes: Set[String]

  /**
   * @return the name of the fix, it does not depend on the place
   */
  protected def fixText: LocalizeValue

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (isAvailable(context.project, element)) fixText else null

  private def isAvailable(project: Project, element: PsiElement): Boolean =
    Option(getTargetExpression(element)).exists { scExpr =>
      implicit val context: Context = Context(scExpr)

      val scope = scExpr.getResolveScope

      def properTargetCollection = isProperTargetCollection(project, scope, scExpr.getTypeAfterImplicitConversion().tr)

      @tailrec def parentNonConvertedCollection(expr: ScExpression): Boolean = expr match {
        case Parent(parenthesised: ScParenthesisedExpr) =>
          parentNonConvertedCollection(parenthesised)
        case Parent(parent: ScExpression) =>
          !isAlreadyConvertedCollection(parent.getTypeAfterImplicitConversion().tr)
        case _ => true
      }

      properTargetCollection && parentNonConvertedCollection(scExpr)
    }

  private def isProperTargetCollection(project: Project, scope: GlobalSearchScope, typeResult: TypeResult)(implicit context: Context): Boolean =
    typeResult.exists { scType =>
      scType.extractClass.exists { psiClass =>
        val colls = targetCollections(project, scope)
        colls.exists(cls => psiClass == cls || psiClass.isInheritor(cls, true))
      }
    }

  private def isAlreadyConvertedCollection(typeResult: TypeResult)(implicit context: Context): Boolean =
    typeResult.exists { scType =>
      scType.extractClass.exists { psiClass =>
        alreadyConvertedPrefixes.exists(psiClass.qualifiedName.startsWith)
      }
    }

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    def addImport(): Unit = {
      val importsHolder: ScImportsHolder =
        Option(PsiTreeUtil.getParentOfType(element, classOf[ScPackaging]))
          .getOrElse(element.getContainingFile.asInstanceOf[ScImportsHolder])
      val path = if (element.newCollectionsFramework) // available since 2.13
        "scala.jdk.CollectionConverters._"
      else
        "scala.collection.JavaConverters._"
      importsHolder.addImportForPath(path)
    }

    def appendAsMethod(): Unit = {
      val expression: ScExpression = getTargetExpression(element)
      // add parentheses around infix, postfix and Scala 3 fewer-braces calls
      val needsParentheses = expression.is[ScSugarCallExpr] || expression.isInScala3File && (expression match {
        case MethodInvocation(_, Seq(block: ScBlockExpr)) => block.isEnclosedByColon
        case _ => false
      })
      val replacementText = s"${expression.getText.parenthesize(needsParentheses)}.$methodName"
      val replacement = createExpressionFromText(replacementText, expression)(using expression.getManager)
      CodeEditUtil.replaceChild(expression.getParent.getNode, expression.getNode, replacement.getNode)
    }

    IntentionPreviewUtils.write { () =>
      addImport()
      appendAsMethod()
    }
  }

  private def getTargetExpression(element: PsiElement): ScExpression = {
    val expr = element.withParentsInFile.takeWhile(!_.is[ScBlock]).findByType[ScExpression].orNull

    if (expr == null) expr
    else {
      val maybeTargetExpr = expr
        .withParentsInFile
        .takeWhile(!_.is[ScBlock])
        .takeWhile(_.is[ScExpression])
        .findByType[ScNewTemplateDefinition, MethodInvocation, ScGenericCall]

      maybeTargetExpr match {
        case Some(gc: ScGenericCall) =>
          // in case it is `java.util.Collections.emptyList[String]()`, include the call as well
          gc.getContext.asOptionOf[MethodInvocation].getOrElse(gc)
        case Some(e: ScExpression) => e
        case _ =>
          // if it is not a `new ...` or a method invocation:
          expr match {
            case ref: ScReferenceExpression =>
              // get the outermost reference expr: `java.util.Collect<caret>ions.emptyList` => include `emptyList`
              ref.withParents
                .takeWhile(_.is[ScReferenceExpression])
                .lastOption.get
                .asInstanceOf[ScExpression]
            case _ => expr
          }
      }
    }
  }
}
