package org.jetbrains.plugins.scala.lang.refactoring.inline

import consulo.language.editor.TargetElementUtil
import consulo.application.progress.ProgressManager
import consulo.localize.LocalizeValue
import consulo.util.lang.function.ThrowingSupplier
import consulo.codeEditor.Editor
import consulo.project.Project
import consulo.language.psi.PsiReference
import consulo.language.editor.refactoring.BaseRefactoringProcessor
import consulo.language.editor.refactoring.inline.InlineOptionsDialog
import consulo.language.editor.refactoring.inline.InlineOptionsDialog.initOccurrencesNumber
import org.jetbrains.annotations.Nls
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.extensions.{ObjectExt, OptionExt, inReadAction}
import org.jetbrains.plugins.scala.lang.psi.api.expr.ScReferenceExpression
import org.jetbrains.plugins.scala.lang.psi.api.toplevel.ScNamedElement
import org.jetbrains.plugins.scala.settings.ScalaApplicationSettings

abstract class ScalaInlineDialog(element: ScNamedElement, title: String, helpId: String)
                                (implicit project: Project, editor: Editor)
  extends InlineOptionsDialog(project, element, LocalizeValue.of(title)) {
  protected val occurrencesNumber: Int =
    ProgressManager.getInstance.runProcessWithProgressSynchronously[Integer, RuntimeException](
      (() => Integer.valueOf(inReadAction(initOccurrencesNumber(element)))): ThrowingSupplier[Integer, RuntimeException],
      LocalizeValue.of(ScalaBundle.message("inline.occurrences.calculate.progress.title")), true, project).intValue

  protected final val referenceAtCaret: Option[PsiReference] =
    TargetElementUtil
      .findReference(editor, editor.getCaretModel.getOffset)
      .toOption

  // Needs to be lazy as it is read while the dialog is built. Otherwise, it will be null if overridden
  protected lazy val reference: Option[PsiReference] =
    referenceAtCaret.filterByType[ScReferenceExpression]

  // the options are built when the dialog is shown, after the constructor
  myInvokedOnReference = reference.isDefined && occurrencesNumber != 1

  protected final def settings: ScalaApplicationSettings = ScalaApplicationSettings.getInstance()

  protected def inlineThisGetter: ScalaApplicationSettings => Boolean
  protected def inlineThisSetter: (ScalaApplicationSettings, Boolean) => Unit
  override protected def isInlineThis: Boolean = inlineThisGetter(settings)

  protected def inlineKeepGetter: ScalaApplicationSettings => Boolean
  protected def inlineKeepSetter: (ScalaApplicationSettings, Boolean) => Unit
  override protected def isKeepTheDeclarationByDefault: Boolean = inlineKeepGetter(settings)

  /**
   * The option to inline all usages but keep the declaration, `null` for none.
   */
  @Nls protected def keepTheDeclarationText: String = null

  final override protected def getKeepTheDeclarationText: LocalizeValue =
    Option(keepTheDeclarationText).fold(LocalizeValue.empty())(LocalizeValue.of(_))

  @Nls protected def nameLabelText: String
  @Nls protected def inlineThisText: String

  final override protected def getNameLabelText: LocalizeValue = LocalizeValue.of(nameLabelText)
  final override protected def getInlineThisText: LocalizeValue = LocalizeValue.of(inlineThisText)

  protected def createProcessor(): BaseRefactoringProcessor

  @Nls protected def getInlineAllUsagesAndRemoveDefinitionText: String
  final override protected def getInlineAllText: LocalizeValue = LocalizeValue.of(
    if (element.isWritable) getInlineAllUsagesAndRemoveDefinitionText
    else ScalaBundle.message("inline.all.usages.in.project"))

  override def getHelpId: String = helpId

  override protected def doAction(): Unit = {
    invokeRefactoring(createProcessor())
    updateSettings()
  }

  private def updateSettings(): Unit = {
    if (isInlineChoiceEnabled) {
      inlineThisSetter(settings, isInlineThisOnly)
    }
    // the keep option is offered and can be chosen - the same rule the dialog builds it with
    if (keepTheDeclarationText != null && allowInlineAll() && !(myInvokedOnReference && canInlineThisOnly())) {
      inlineKeepSetter(settings, isKeepTheDeclaration)
    }
  }
}
