package org.jetbrains.plugins.scala.annotator.quickfix

import consulo.language.editor.inspection.EditorQuickFixOnPsiElement
import consulo.localize.LocalizeValue
import consulo.language.editor.intention.preview.IntentionPreviewUtils
import consulo.codeEditor.Editor
import consulo.project.Project
import consulo.language.psi.{PsiElement, PsiFile}
import org.jetbrains.plugins.scala.codeInspection.ScalaInspectionBundle
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory

class AddCallParenthesesQuickFix(reference: PsiElement) extends EditorQuickFixOnPsiElement(reference) {
  override def invoke(project: Project, psiFile: PsiFile, editor: Editor, startElement: PsiElement, endElement: PsiElement): Unit = {
    if (!reference.isValid) return

    val replacement = ScalaPsiElementFactory.createExpressionFromText(s"${reference.getText}()", reference)(using project)

    IntentionPreviewUtils.write { () =>
      reference.replace(replacement)
    }
  }

  override def getText: LocalizeValue = LocalizeValue.of(ScalaInspectionBundle.message("add.call.parentheses"))
}
