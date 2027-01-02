package org.jetbrains.plugins.scala.annotator.createFromUsage

import consulo.language.editor.inspection.LocalQuickFix
import consulo.language.editor.inspection.ProblemDescriptor
import consulo.language.editor.template.TemplateBuilderFactory
import consulo.language.editor.intention.preview.{IntentionPreviewInfo, IntentionPreviewUtils}
import consulo.language.editor.template.TemplateBuilder
import consulo.language.editor.{CodeInsightUtilCore, FileModificationService}
import consulo.fileEditor.history.IdeDocumentHistory
import consulo.project.Project
import consulo.language.psi.util.PsiTreeUtil
import consulo.language.psi.{PsiDocumentManager, PsiElement}
import org.jetbrains.plugins.scala.annotator.TemplateUtils
import org.jetbrains.plugins.scala.extensions._
import org.jetbrains.plugins.scala.lang.psi.ScalaPsiUtil
import org.jetbrains.plugins.scala.lang.psi.api.statements.ScFunction
import org.jetbrains.plugins.scala.lang.psi.api.toplevel.templates.ScExtendsBlock
import org.jetbrains.plugins.scala.lang.psi.api.toplevel.typedef._
import org.jetbrains.plugins.scala.lang.psi.api.{ScalaFile, ScalaPsiElement}
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory._
import org.jetbrains.plugins.scala.lang.psi.impl.source.ScalaCodeFragment
import org.jetbrains.plugins.scala.project.ProjectContext
import org.jetbrains.plugins.scala.util.TypeAnnotationUtil

import scala.util.chaining.scalaUtilChainingOps

abstract class CreateApplyOrUnapplyQuickFix(td: ScTypeDefinition)
        extends LocalQuickFix {
  private implicit val ctx: ProjectContext = td.projectContext

  override def isAvailable(descriptor: ProblemDescriptor): Boolean = {
    if (!td.isValid) return false
    td.getContainingFile match {
      case _: ScalaCodeFragment => false
      case f: ScalaFile if f.isWritable => true
      case _ => false
    }
  }

  override def startInWriteAction: Boolean = false

  protected def createEntity(block: ScExtendsBlock, text: String): PsiElement = {
    val templateBody = block.getOrCreateTemplateBody
    val anchor = templateBody.getFirstChild
    val holder = anchor.getParent
    val hasMembers = holder.children.containsInstanceOf[ScMember]

    val entity = holder.addAfter(createElementFromText(text, block), anchor)
    if (hasMembers) holder.addAfter(createNewLine(), entity)

    entity
  }

  protected def methodType: Option[String]

  protected def methodText: String

  protected def addElementsToTemplate(method: ScFunction, builder: TemplateBuilder): Unit

  private def createAndAdjustEntity(definition: ScTypeDefinition): ScFunction = {
    val entity = createEntity(definition.extendsBlock, methodText).asInstanceOf[ScFunction]
    ScalaPsiUtil.adjustTypes(entity)
    entity.tap {
      case scalaPsi: ScalaPsiElement => TypeAnnotationUtil.removeTypeAnnotationIfNeeded(scalaPsi)
      case null =>
    }
  }

  override def applyFix(project: Project, descriptor: ProblemDescriptor): Unit = {
    val editor = descriptor.getEditor
    val file = descriptor.getFile
    PsiDocumentManager.getInstance(project).commitAllDocuments()

    if (!FileModificationService.getInstance.prepareFileForWrite(file)) return

    IdeDocumentHistory.getInstance(project).includeCurrentPlaceAsChangePlace()

    inWriteAction {
      val entity = createAndAdjustEntity(td)

      val builder = TemplateBuilderFactory.getInstance().createTemplateBuilder(entity)

      addElementsToTemplate(entity, builder)

      CodeInsightUtilCore.forcePsiPostprocessAndRestoreElement(entity)

      val template = builder.buildTemplate()
      TemplateUtils.positionCursorAndStartTemplate(entity, template, editor)
    }
  }

  override def generatePreview(project: Project, previewDescriptor: ProblemDescriptor): IntentionPreviewInfo = {
    val file = previewDescriptor.getFile
    if (td.getContainingFile != IntentionPreviewUtils.getOriginalFile(file)) return IntentionPreviewInfo.EMPTY
    createAndAdjustEntity(PsiTreeUtil.findSameElementInCopy(td, file))
    IntentionPreviewInfo.DIFF
  }
}
