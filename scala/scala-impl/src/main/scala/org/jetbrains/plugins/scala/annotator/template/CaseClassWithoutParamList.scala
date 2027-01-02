package org.jetbrains.plugins.scala.annotator.template

import consulo.language.editor.inspection.LocalQuickFix
import consulo.language.editor.inspection.ProblemDescriptor
import consulo.localize.LocalizeValue
import consulo.language.editor.inspection.FileModifier
import consulo.language.editor.inspection.ProblemHighlightType
import consulo.application.dumb.DumbAware
import consulo.project.Project
import consulo.language.psi.util.PsiTreeUtil
import consulo.language.psi.{PsiElement, PsiFile}
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.annotator.{AnnotatorPart, ScalaAnnotationHolder}
import org.jetbrains.plugins.scala.lang.lexer.ScalaTokenType.ObjectKeyword
import org.jetbrains.plugins.scala.lang.psi.api.toplevel.typedef.ScClass
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory._
import org.jetbrains.plugins.scala.project.ProjectPsiElementExt
import org.jetbrains.plugins.scala.api.project.ScalaLanguageLevel

object CaseClassWithoutParamList extends AnnotatorPart[ScClass] with DumbAware {

  override def annotate(element: ScClass, typeAware: Boolean)
                       (implicit holder: ScalaAnnotationHolder): Unit = {
    def createAnnotation(nameId: PsiElement, fixes: Iterable[LocalQuickFix]): Unit = {
      if (element.scalaLanguageLevel.exists(_ >= ScalaLanguageLevel.Scala_2_11)) {
        val message = ScalaBundle.message("case.classes.without.parameter.list.not.allowed")
        holder.createErrorAnnotation(nameId, message, fixes)
      }
      else {
        val message = ScalaBundle.message("case.classes.without.parameter.list.deprecated")
        holder.createWarningAnnotation(nameId, message, ProblemHighlightType.LIKE_DEPRECATED, fixes)
      }
    }

    if (element.isCase && !element.clauses.exists(_.clauses.nonEmpty)) {
      val nameId = element.nameId
      if (nameId != null) {
        val fixes = Seq(new ConvertToObjectFix(element), new AddEmptyParenthesesToPrimaryConstructorFix(element))
        createAnnotation(nameId, fixes)
      }
    }
  }
}

final class AddEmptyParenthesesToPrimaryConstructorFix(c: ScClass) extends LocalQuickFix with DumbAware {

  override def getName: LocalizeValue = LocalizeValue.of(ScalaBundle.message("family.name.add.empty.parentheses"))

  override def startInWriteAction: Boolean = true

  override def isAvailable(descriptor: ProblemDescriptor): Boolean =
    c.isValid

  override def applyFix(project: Project, descriptor: ProblemDescriptor): Unit =
    c.clauses.foreach(_.addClause(createClauseFromText(features = c)(using c.getManager)))

  override def getFileModifierForPreview(target: PsiFile): FileModifier =
    new AddEmptyParenthesesToPrimaryConstructorFix(PsiTreeUtil.findSameElementInCopy(c, target))
}

final class ConvertToObjectFix(c: ScClass) extends LocalQuickFix with DumbAware {
  override def getName: LocalizeValue = LocalizeValue.of(ScalaBundle.message("family.name.convert.to.object"))

  override def startInWriteAction: Boolean = true

  override def isAvailable(descriptor: ProblemDescriptor): Boolean =
    c.isValid

  override def applyFix(project: Project, descriptor: ProblemDescriptor): Unit = {
    val classKeywordTextRange = c.targetToken.getTextRange

    val objectText = c.getText.patch(
      classKeywordTextRange.getStartOffset - c.getTextRange.getStartOffset,
      ObjectKeyword.text,
      classKeywordTextRange.getLength
    )

    val objectElement = ScalaPsiElementFactory.createObjectWithContext(objectText, c.getContext, c)
    c.replace(objectElement)
    // TODO update references to class.
    // new X  -> X
    // x: X   -> x: X.type
  }

  override def getFileModifierForPreview(target: PsiFile): FileModifier =
    new ConvertToObjectFix(PsiTreeUtil.findSameElementInCopy(c, target))
}
