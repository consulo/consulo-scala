package org.jetbrains.plugins.scala.lang.refactoring.extractMethod.duplicates

import consulo.application.{Application, ApplicationManager}
import consulo.codeEditor.Editor
import consulo.document.util.TextRange
import consulo.language.editor.refactoring.localize.RefactoringLocalize
import consulo.language.editor.refactoring.util.DuplicatesReplacer
import consulo.language.psi.util.PsiTreeUtil
import consulo.language.psi.{PsiComment, PsiElement, PsiWhiteSpace}
import consulo.localize.LocalizeValue
import consulo.logging.Logger
import consulo.project.Project
import consulo.ui.annotation.{RequiredUIAccess => RequiresEdt}
import consulo.ui.{MessageBoxes, UIAccess}
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.extensions._
import org.jetbrains.plugins.scala.lang.lexer.ScalaTokenTypes
import org.jetbrains.plugins.scala.lang.psi.TypeAdjuster
import org.jetbrains.plugins.scala.lang.psi.api.expr.{ScExpression, ScReferenceExpression}
import org.jetbrains.plugins.scala.lang.refactoring.extractMethod.{ScalaExtractMethodSettings, ScalaExtractMethodUtils}

import java.util.concurrent.CompletableFuture
import java.util.function.{Consumer, Function => JFunction}
import scala.jdk.CollectionConverters._

object DuplicatesUtil {
  private val LOG = Logger.getInstance(DuplicatesUtil.getClass)

  def isSignificant(e: PsiElement): Boolean = e match {
    case _: PsiWhiteSpace => false
    case _: PsiComment => false
    case ElementType(tp) if tp == ScalaTokenTypes.tSEMICOLON => false
    case _ => true
  }

  def filtered(elements: Seq[PsiElement]): Seq[PsiElement] = {
    elements.filter(isSignificant)
  }

  def filteredChildren(element: PsiElement): Seq[PsiElement] = {
    filtered(element.children.toSeq)
  }

  def isUnder(element: PsiElement, parents: Seq[PsiElement]): Boolean = {
    parents.exists(PsiTreeUtil.isAncestor(_, element, false))
  }

  def canBeEquivalent(pattern: PsiElement, candidate: PsiElement): Boolean = {
    (pattern, candidate) match {
      case (_: ScReferenceExpression, _: ScExpression) => true
      case (ElementType(tp1), ElementType(tp2)) => tp1 == tp2
        //todo this expressions, return statements, infix expressions
    }
  }

  def withFilteredForwardSiblings(element: PsiElement, size: Int): Option[Seq[PsiElement]] = {
    val siblingIterator = element.nextSiblings
    val siblings = element +: siblingIterator.withFilter(isSignificant).take(size - 1).toSeq
    if (siblings.size < size) None
    else Some(siblings)
  }

  def findDuplicates(settings: ScalaExtractMethodSettings): Seq[DuplicateMatch] = {
    val pattern = new DuplicatePattern(filtered(settings.elements.toSeq), settings.parameters.toSeq)(using settings.projectContext)
    pattern.findDuplicates(settings.nextSibling.getParent)
  }

  /**
   * Asks which of the duplicates to replace with a call of the extracted method and replaces them. The questions are
   * asked asynchronously, so the call returns before they are answered: it has to be made outside of a write action
   * and of a command.
   */
  @RequiresEdt
  def processDuplicates(duplicates: Seq[DuplicateMatch], settings: ScalaExtractMethodSettings)
                       (implicit project: Project, editor: Editor): Unit = {
    val typeAdjuster = new TypeAdjuster()
    val unitTestMode = ApplicationManager.getApplication.isUnitTestMode

    val title: DuplicatesReplacer.PromptTitle = (index: Int, total: Int) =>
      RefactoringLocalize.processMethodsDuplicatesTitle(Int.box(index), Int.box(total), settings.methodName)
    val rangeGetter: JFunction[DuplicateMatch, TextRange] = (d: DuplicateMatch) =>
      if (d.candidates.forall(_.isValid)) d.textRange else null
    // the types are adjusted in the command of the replacement, so they are undone together with it
    val replacer: Consumer[DuplicateMatch] = (d: DuplicateMatch) => {
      ScalaExtractMethodUtils.replaceWithMethodCall(settings, d, typeAdjuster)
      if (!unitTestMode) typeAdjuster.adjustTypes()
    }

    // every duplicate is highlighted and asked about; nothing is asked in the unit test mode
    def replaceDuplicates(): CompletableFuture[?] =
      DuplicatesReplacer.replaceAsync[DuplicateMatch](
        project,
        editor,
        duplicates.asJava,
        title,
        LocalizeValue.of(ScalaBundle.message("process.duplicates")),
        rangeGetter,
        replacer
      )

    if (unitTestMode) {
      replaceDuplicates()
      return
    }

    def replaceDuplicatesAndLog(): Unit =
      replaceDuplicates().whenComplete((_, error) => if (error != null) LOG.error(error))

    if (duplicates.size == 1) {
      // the only duplicate is shown with its own question at once
      replaceDuplicatesAndLog()
      return
    }

    val message = RefactoringLocalize.zeroHasDetected1CodeFragmentsInThisFileThatCanBeReplacedWithACallToExtractedMethod(
      Application.get().getName, Int.box(duplicates.size))
    MessageBoxes.yesNo()
      .title(LocalizeValue.of(ScalaBundle.message("process.duplicates")))
      .text(message)
      .showAsync(project)
      .thenAcceptAsync(
        (answer: java.lang.Boolean) => if (java.lang.Boolean.TRUE == answer) replaceDuplicatesAndLog(),
        UIAccess.current()
      )
      .whenComplete((_, error) => if (error != null) LOG.error(error))
  }
}
