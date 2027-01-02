package org.jetbrains.plugins.scala.codeInsight.intention

import consulo.language.editor.intention.ElementIntentionTool
import consulo.language.editor.intention.IntentionContext
import consulo.localize.LocalizeValue

import consulo.codeEditor.Editor
import consulo.project.Project
import consulo.language.psi.PsiElement
import org.jetbrains.annotations.Nls

abstract class AbstractIntention(@Nls text: String, @Nls familyName: String)
                                (f: (Project, Editor) => PartialFunction[PsiElement, Unit])
  extends ElementIntentionTool {

  override def getName: LocalizeValue = LocalizeValue.of(familyName)

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (f(context.project, context.editor).isDefinedAt(element)) LocalizeValue.of(text) else null

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit =
    f(context.project, context.editor)(element)
}
