package org.jetbrains.plugins.scala.annotator.element

import consulo.language.editor.inspection.LocalQuickFix
import consulo.language.editor.inspection.ProblemDescriptor
import consulo.localize.LocalizeValue
import consulo.language.editor.inspection.FileModifier
import consulo.language.editor.inspection.ProblemHighlightType
import consulo.application.dumb.DumbAware
import consulo.project.Project
import consulo.language.psi.PsiFile
import consulo.language.psi.util.PsiTreeUtil
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.annotator.ScalaAnnotationHolder
import org.jetbrains.plugins.scala.codeInspection.caseClassParamInspection.RemoveValFromForBindingIntentionAction
import org.jetbrains.plugins.scala.lang.lexer.ScalaTokenTypes
import org.jetbrains.plugins.scala.lang.psi.api.expr.{ScForBinding, ScPatternedEnumerator}

object ScForBindingAnnotator extends ElementAnnotator[ScForBinding] with DumbAware {

  override def annotate(element: ScForBinding, typeAware: Boolean)
                       (implicit holder: ScalaAnnotationHolder): Unit = {
    element.valKeyword.foreach { valKeyword =>
      holder.createWarningAnnotation(
        valKeyword,
        ScalaBundle.message("enumerators.binding.val.keyword.deprecated"),
        ProblemHighlightType.LIKE_DEPRECATED,
        new RemoveValFromForBindingIntentionAction(element)
      )
    }

    // TODO: this is quite the same as ScGeneratorAnnotator.annotate has
    //  looks like the presentation (message and style) of these two errors is not the best, maybe rethink?
    element.caseKeyword.foreach { caseKeyword =>
      holder.createWarningAnnotation(
        caseKeyword,
        ScalaBundle.message("enumerators.binding.case.keyword.found"),
        ProblemHighlightType.GENERIC_ERROR,
        new RemoveCaseFromPatternedEnumeratorFix(element)
      )
    }
  }

  final class RemoveCaseFromPatternedEnumeratorFix(enumerator: ScPatternedEnumerator)
    extends LocalQuickFix
      with DumbAware {
    override def getName: LocalizeValue = LocalizeValue.of(ScalaBundle.message("remove.case"))

    override def applyFix(project: Project, descriptor: ProblemDescriptor): Unit = {
      if (!enumerator.isValid) return
      enumerator.findChildrenByType(ScalaTokenTypes.kCASE).foreach(_.delete())
    }

    override def startInWriteAction(): Boolean = true

    override def getFileModifierForPreview(target: PsiFile): FileModifier =
      new RemoveCaseFromPatternedEnumeratorFix(PsiTreeUtil.findSameElementInCopy(enumerator, target))
  }
}
