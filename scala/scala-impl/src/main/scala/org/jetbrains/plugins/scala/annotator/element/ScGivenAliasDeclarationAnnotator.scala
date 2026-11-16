package org.jetbrains.plugins.scala.annotator.element

import consulo.language.editor.intention.SyntheticIntentionAction
import consulo.localize.LocalizeValue
import consulo.language.editor.template.TemplateBuilder
import consulo.language.editor.template.TemplateBuilderFactory
import consulo.language.editor.CodeInsightUtilCore
import org.jetbrains.plugins.scala.compat.codeInsight.intention.preview.IntentionPreviewUtils
import consulo.language.editor.inspection.FileModifier
import consulo.language.editor.intention.IntentionAction
import consulo.language.editor.inspection.ProblemHighlightType
import consulo.application.ApplicationManager
import consulo.codeEditor.Editor
import consulo.application.dumb.DumbAware
import consulo.project.Project
import consulo.language.psi.util.PsiTreeUtil
import consulo.language.psi.{PsiElement, PsiFile}
import org.jetbrains.annotations.Nls
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.annotator.{ScalaAnnotationHolder, TemplateUtils}
import org.jetbrains.plugins.scala.codeInsight.intention.types.ChooseValueExpression
import org.jetbrains.plugins.scala.extensions.{NonNullObjectExt, ObjectExt}
import org.jetbrains.plugins.scala.lang.psi.api.toplevel.typedef.{ScGivenAliasDeclaration, ScGivenAliasDefinition, ScTrait}
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory.createPsiElementFromText
import org.jetbrains.plugins.scala.lang.refactoring.namesSuggester.NameSuggester
import org.jetbrains.plugins.scala.lang.refactoring.util.ScalaVariableValidator
import org.jetbrains.plugins.scala.project.{ProjectPsiElementExt, ScalaFeatures}

object ScGivenAliasDeclarationAnnotator extends ElementAnnotator[ScGivenAliasDeclaration] with DumbAware {
  override def annotate(decl: ScGivenAliasDeclaration, typeAware: Boolean)
                       (implicit holder: ScalaAnnotationHolder): Unit = {
    if (decl.features.`new context bounds and givens`) {
      val maybeFix =
        Option(decl.getContainingClass)
          .filter(_.is[ScTrait])
          .map(_ => new ReplaceWithDeferredGivenQuickFix(decl))

      holder.createWarningAnnotation(
        decl,
        ScalaBundle.message("abstract.given.is.deprecated"),
        ProblemHighlightType.LIKE_DEPRECATED,
        maybeFix
      )
    }

    checkAnonymousGivenDeclaration(decl)
  }

  private def checkAnonymousGivenDeclaration(decl: ScGivenAliasDeclaration)
                                            (implicit holder: ScalaAnnotationHolder): Unit =
    decl.nameElement match {
      case None =>
        val fixes =
          new ImplementAnonymousAbstractGivenFix(decl) ::
            new NameAnonymousAbstractGivenFix(decl) ::
            Nil

        holder.createErrorAnnotation(decl, ScalaBundle.message("given.alias.declaration.must.be.named"), fixes)
      case _ =>
    }

  private class ReplaceWithDeferredGivenQuickFix(
    decl: ScGivenAliasDeclaration
  ) extends SyntheticIntentionAction with DumbAware {
    override def startInWriteAction(): Boolean = true
    override def getText: LocalizeValue        = LocalizeValue.of(fixDescription)

    override def isAvailable(project: Project, editor: Editor, file: PsiFile): Boolean =
      decl.isValid

    override def invoke(project: Project, editor: Editor, file: PsiFile): Unit = {
      val deferredGiven =
        ScalaPsiElementFactory.createMethodFromText(
          decl.getText + " = scala.compiletime.deferred",
          ScalaFeatures.forPsiOrDefault(decl)
        )(using decl)

      decl.replace(deferredGiven)
    }
  }

  @Nls
  val fixDescription: String = ScalaBundle.message("replace.with.deferred.given")
}

private[element] abstract class AnonymousGivenAliasDeclarationQuickFix(declaration: ScGivenAliasDeclaration) extends IntentionAction {
  override def startInWriteAction(): Boolean = true

  def getFamilyName: String

  override def getText: LocalizeValue = LocalizeValue.of(getFamilyName)

  override def isAvailable(project: Project, editor: Editor, file: PsiFile): Boolean =
    declaration.isValid && declaration.nameElement.isEmpty

  final override def invoke(project: Project, editor: Editor, file: PsiFile): Unit =
    doInvoke(using editor, project)

  protected def doInvoke(implicit editor: Editor, project: Project): Unit

  protected def runTemplate(builder: TemplateBuilder, context: PsiElement)
                           (implicit editor: Editor): Unit = {
    val template = builder.buildTemplate()
    TemplateUtils.startTemplateAtElement(editor, template, context)
  }
}

private[element] final class ImplementAnonymousAbstractGivenFix(declaration: ScGivenAliasDeclaration)
  extends AnonymousGivenAliasDeclarationQuickFix(declaration)
    with DumbAware with SyntheticIntentionAction {
  override def getFamilyName: String = ScalaBundle.message("family.name.implement.anonymous.abstract.given")

  override def getFileModifierForPreview(target: PsiFile): FileModifier =
    new ImplementAnonymousAbstractGivenFix(PsiTreeUtil.findSameElementInCopy(declaration, target))

  override protected def doInvoke(implicit editor: Editor, project: Project): Unit = {
    val newElement = declaration.replace(createPsiElementFromText(s"${declaration.getText} = ???", features = declaration))

    if (!IntentionPreviewUtils.isIntentionPreviewActive) {
      CodeInsightUtilCore.forcePsiPostprocessAndRestoreElement(newElement) match {
        case definition: ScGivenAliasDefinition =>
          definition.body.foreach { body =>
            val builder = TemplateBuilderFactory.getInstance().createTemplateBuilder(body)
            builder.replaceElement(body, body.getText)
            runTemplate(builder, body)
          }
        case _ =>
      }
    }
  }
}

private[element] final class NameAnonymousAbstractGivenFix(declaration: ScGivenAliasDeclaration)
  extends AnonymousGivenAliasDeclarationQuickFix(declaration) with SyntheticIntentionAction {
  override def getFamilyName: String = ScalaBundle.message("family.name.give.a.name.to.anonymous.abstract.given")

  override def getFileModifierForPreview(target: PsiFile): FileModifier =
    new NameAnonymousAbstractGivenFix(PsiTreeUtil.findSameElementInCopy(declaration, target))

  override protected def doInvoke(implicit editor: Editor, project: Project): Unit = {
    val typeElement = declaration.typeElement match {
      case Some(te) => te
      case None =>
        return
    }

    val declContext = declaration.getContext
    val validator = new ScalaVariableValidator(declaration, false, declContext, declContext)
    val suggestedNames =
      NameSuggester.suggestNames(declaration, validator)
        .pipeIf(ApplicationManager.getApplication.isUnitTestMode)(_.sorted.reverse)
    val firstName = suggestedNames.head

    editor.getDocument.insertString(typeElement.getTextRange.getStartOffset, firstName + ": ")

    if (!IntentionPreviewUtils.isIntentionPreviewActive) {
      CodeInsightUtilCore.forcePsiPostprocessAndRestoreElement(declaration) match {
        case decl: ScGivenAliasDeclaration =>
          decl.nameElement.foreach { nameElement =>
            val builder = TemplateBuilderFactory.getInstance().createTemplateBuilder(nameElement)
            builder.replaceElement(nameElement, new ChooseStringValueExpression(suggestedNames, firstName))
            runTemplate(builder, nameElement)
          }
        case null =>
      }
    }
  }

  private class ChooseStringValueExpression(items: Seq[String], defaultItem: String)
    extends ChooseValueExpression(items, defaultItem) {
    override def lookupString(element: String): String = element

    override def result(element: String): String = element
  }
}
