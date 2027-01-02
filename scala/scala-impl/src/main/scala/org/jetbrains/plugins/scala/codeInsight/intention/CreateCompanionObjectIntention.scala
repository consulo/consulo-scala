package org.jetbrains.plugins.scala.codeInsight.intention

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

import consulo.language.editor.intention.preview.IntentionPreviewUtils
import consulo.codeEditor.Editor
import consulo.application.dumb.DumbAware
import consulo.project.Project
import consulo.language.codeStyle.CodeStyleManager
import consulo.language.psi.{PsiDocumentManager, PsiElement}
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.codeInsight.intention.CreateCompanionObjectIntention.createCompanionObject
import org.jetbrains.plugins.scala.extensions.Parent
import org.jetbrains.plugins.scala.lang.formatting.settings.ScalaCodeStyleSettings
import org.jetbrains.plugins.scala.lang.psi.api.toplevel.typedef.{ScTypeDefinitionLike, ScObject}
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory

/**
  * mattfowler
  * 5/21/2016
  */
@ExtensionImpl
class CreateCompanionObjectIntention extends ElementIntentionTool with DumbAware {
  override def getId: String = "scala.CreateCompanionObjectIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array.empty

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.createCompanionObjectDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.createCompanionObjectBefore(), ScalaIntentionLocalize.createCompanionObjectAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaBundle.message("family.name.create.companion.object"))

  override protected def applyFix(context: IntentionContext, psiElement: PsiElement): Unit = {
    val project = context.project
    val editor = context.editor
    getTypeIfAvailable(psiElement).foreach { clazz =>
      val companion = createCompanionObject(clazz)
      val parent = clazz.getParent
      val obj = parent.addAfter(companion, psiElement.getParent)
      if (ScalaCodeStyleSettings.getInstance(project).USE_SCALAFMT_FORMATTER)
        parent.addAfter(ScalaPsiElementFactory.createNewLine()(using project), psiElement.getParent)

      if (!IntentionPreviewUtils.isPreviewElement(psiElement))
        moveCaret(project, editor, obj)
    }
  }

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (isAvailable(element)) LocalizeValue.of(ScalaBundle.message("create.companion.object.for.class")) else null

  private def isAvailable(psiElement: PsiElement): Boolean =
    getTypeIfAvailable(psiElement).exists(_.baseCompanion.isEmpty)

  private def moveCaret(project: Project, editor: Editor, obj: PsiElement): Unit = {
    val document = editor.getDocument
    PsiDocumentManager.getInstance(project).doPostponedOperationsAndUnblockDocument(document)
    val startOffset = obj.getTextRange.getStartOffset
    val nextLine = document.getLineNumber(startOffset) + 1
    CodeStyleManager.getInstance(project).adjustLineIndent(document, document.getLineStartOffset(nextLine))
    editor.getCaretModel.moveToOffset(document.getLineEndOffset(nextLine))
  }

  private def getTypeIfAvailable(psiElement: PsiElement): Option[ScTypeDefinitionLike] = {
    psiElement match {
      case Parent(td: ScTypeDefinitionLike) if psiElement == td.nameId && !td.isObject && td.canHaveCompanion => Some(td)
      case _ => None
    }
  }
}

object CreateCompanionObjectIntention {
  import ScalaPsiElementFactory.TemplateDefKind

  private[codeInsight] def createCompanionObject(clazz: ScTypeDefinitionLike): ScObject =
    ScalaPsiElementFactory.TemplateDefinitionBuilder(
      kind = TemplateDefKind.Object,
      name = clazz.name,
      body = "\n \n",
      context = clazz.getContext,
      child = clazz,
      needsBlock = true
    ).createTemplateDefinition().asInstanceOf[ScObject]
}
