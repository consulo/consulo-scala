package org.jetbrains.plugins.scala.codeInsight.intention

import consulo.localize.LocalizeValue

import consulo.annotation.component.ExtensionImpl
import consulo.language.editor.intention.IntentionMetaData

import consulo.language.editor.intention.PsiElementBaseIntentionAction
import org.jetbrains.plugins.scala.compat.codeInsight.intention.preview.IntentionPreviewUtils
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
@IntentionMetaData(ignoreId = "scala.CreateCompanionObjectIntention", fileExtensions = Array("scala"), categories = Array("Scala"))
class CreateCompanionObjectIntention extends PsiElementBaseIntentionAction with DumbAware {
  override def getText: LocalizeValue = LocalizeValue.of(ScalaBundle.message("create.companion.object.for.class"))

  override def invoke(project: Project, editor: Editor, psiElement: PsiElement): Unit = {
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

  override def isAvailable(project: Project, editor: Editor, psiElement: PsiElement): Boolean =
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

  def getFamilyName: String = ScalaBundle.message("family.name.create.companion.object")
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
