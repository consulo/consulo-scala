package org.jetbrains.plugins.scala
package scalai18n
package codeInspection
package i18n
package internal

import org.jetbrains.plugins.scala.api.ScalaFileType
import consulo.language.editor.intention.IntentionContext
import com.intellij.java.language.JavaLanguage
import consulo.language.Language
import consulo.language.editor.intention.IntentionExample
import consulo.localize.LocalizeValue
import consulo.scala.localize.ScalaIntentionLocalize
import java.util
import com.intellij.java.language.psi.{JavaPsiFacade, PsiBinaryExpression, PsiExpression, PsiImportHolder, PsiJavaFile, PsiLiteralExpression}
import consulo.annotation.component.ExtensionImpl
import consulo.language.psi.PsiElement
import consulo.language.psi.scope.GlobalSearchScope
import org.jetbrains.plugins.scala.codeInsight.intention.AbstractIntention
import org.jetbrains.plugins.scala.extensions._
import org.jetbrains.plugins.scala.scalai18n.codeInspection.i18n.internal.JavaExtractStringToBundleInspection._
import BundleExtraction._
import org.jetbrains.plugins.scala.project.ProjectExt

import scala.annotation.tailrec

//noinspection ScalaExtractStringToBundle
@ExtensionImpl
class JavaExtractStringToBundleInspection extends AbstractIntention(
  "Extract to Bundle",
  "Extract Java String to Intellj Bundle"
)(
  (project, _) => {
    case MostUpperStringExpression(e, parts) =>
      executeBundleExtraction(e, parts, project) {
        case BundleExtractionInfo(bundleClassName, bundleQualifiedClassName, key, arguments) =>
          val importsHolder: PsiImportHolder = e.getContainingFile.asInstanceOf[PsiJavaFile]
          JavaPsiFacade.getInstance(project)
            .findClass(bundleQualifiedClassName, GlobalSearchScope.projectScope(project))
            .nullSafe
            .foreach(importsHolder.importClass)

          // replace string with message call
          val argString =
            if (arguments.isEmpty) ""
            else arguments.mkString(", ", ", ", "")
          e.replace(JavaPsiFacade.getElementFactory(project).createExpressionFromText(
            s"""$bundleClassName.message("$key"$argString)""",
            null
          ))
      }
  }
) {
  override def getId: String = "scala.JavaExtractStringToBundleInspection"

  override def getLanguage: Language = JavaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupInternal())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.javaExtractStringToBundleDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.javaExtractStringToBundleBefore(), ScalaIntentionLocalize.javaExtractStringToBundleAfter())
  )

  override def startInWriteAction = false

  // Only show in our project
  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (ScalaI18nInternalInspection.isEnabledIn(context.project)) super.getFixName(context, element) else null
}

object JavaExtractStringToBundleInspection {
  object JavaString {
    def unapply(lit: PsiLiteralExpression): Option[String] =
      lit.getValue.asOptionOf[String]
  }

  object MostUpperStringExpression {
    def unapply(e: PsiElement): Option[(PsiExpression, Seq[ExtractPart])] = e match {
      case Parent(e@JavaString(_)) =>
        val mostUpper = findMostUpper(e)
        Some(mostUpper -> extractParts(mostUpper))
      case _ => None
    }

    @tailrec
    private def findMostUpper(expr: PsiExpression): PsiExpression = expr.getParent match {
      case op@JavaPlusOp(_, _) => findMostUpper(op)
      case _ => expr
    }

    private def extractParts(expr: PsiExpression): Seq[ExtractPart] = expr match {
      case JavaPlusOp(left, right) => extractParts(left) ++ extractParts(right)
      case JavaString(str) => Seq(TextPart(str))
      case expr => Seq(ExprPart(expr.getText))
    }

    private object JavaPlusOp {
      def unapply(bin: PsiBinaryExpression): Option[(PsiExpression, PsiExpression)] =
        bin.getOperationSign.textMatches("+").option(bin.getLOperand -> bin.getROperand)
    }
  }
}