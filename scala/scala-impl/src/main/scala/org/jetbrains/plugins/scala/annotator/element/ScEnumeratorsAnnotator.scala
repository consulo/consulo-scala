package org.jetbrains.plugins.scala.annotator.element

import consulo.language.editor.inspection.LocalQuickFix
import consulo.language.editor.inspection.ProblemDescriptor
import consulo.localize.LocalizeValue
import consulo.language.editor.inspection.FileModifier
import consulo.application.dumb.DumbAware
import consulo.project.Project
import consulo.language.psi.util.PsiTreeUtil
import consulo.language.psi.{PsiElement, PsiFile, PsiWhiteSpace}
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.annotator.ScalaAnnotationHolder
import org.jetbrains.plugins.scala.extensions._
import org.jetbrains.plugins.scala.lang.lexer.ScalaTokenTypes
import org.jetbrains.plugins.scala.lang.psi.api.expr.ScEnumerators

object ScEnumeratorsAnnotator extends ElementAnnotator[ScEnumerators] with DumbAware {

  override def annotate(enumerators: ScEnumerators, typeAware: Boolean)
                       (implicit holder: ScalaAnnotationHolder): Unit = {
    val msg = ScalaBundle.message("semicolon.not.allowed.here")
    findErroneousSemicolons(enumerators).foreach { errSemicolon =>
      holder.createErrorAnnotation(errSemicolon, msg, new RemoveErrorSemicolonIntentionAction(enumerators))
    }
  }

  private final class RemoveErrorSemicolonIntentionAction(enumerators: ScEnumerators)
    extends LocalQuickFix
      with DumbAware {
    override def getName: LocalizeValue = LocalizeValue.of(ScalaBundle.message("remove.all.erroneous.semicolons.from.forexpression"))

    override def applyFix(project: Project, descriptor: ProblemDescriptor): Unit =
      findErroneousSemicolons(enumerators).foreach(_.delete())

    override def startInWriteAction(): Boolean = true

    override def getFileModifierForPreview(target: PsiFile): FileModifier =
      new RemoveErrorSemicolonIntentionAction(PsiTreeUtil.findSameElementInCopy(enumerators, target))
  }

  private def findErroneousSemicolons(enumerators: ScEnumerators): Seq[PsiElement] = {
    val allChildren = enumerators.children.filter(!_.is[PsiWhiteSpace]).toSeq
    if (allChildren.isEmpty)
      return Seq.empty

    var lastInitialSemicolon = Option.empty[PsiElement]
    val errSemiBuilder = Seq.newBuilder[PsiElement]
    var canHaveSemicolon = false
    allChildren.foreach {
      case Whitespace(_) =>
      case semi@ElementType(ScalaTokenTypes.tSEMICOLON) =>
        if (canHaveSemicolon) lastInitialSemicolon = Some(semi)
        else errSemiBuilder += semi

        canHaveSemicolon = false
      case _ =>
        lastInitialSemicolon = None
        canHaveSemicolon = true
    }
    errSemiBuilder ++= lastInitialSemicolon
    errSemiBuilder.result()
  }
}
