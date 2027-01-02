package org.jetbrains.plugins.scala.codeInsight.intention.types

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

import consulo.language.psi.PsiElement
import consulo.language.impl.psi.LeafPsiElement
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.extensions._
import org.jetbrains.plugins.scala.lang.psi.api.base.ScReference
import org.jetbrains.plugins.scala.lang.psi.api.toplevel.imports.ScImportExpr
import org.jetbrains.plugins.scala.lang.psi.{ScalaPsiUtil, TypeAdjuster}

@ExtensionImpl
class AdjustTypesIntention extends ElementIntentionTool {
  override def getId: String = "scala.AdjustTypesIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupType())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.adjustTypesDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.adjustTypesBefore(), ScalaIntentionLocalize.adjustTypesAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaBundle.message("family.name.adjust.types"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (isAvailable(element)) getName else null

  private def isAvailable(element: PsiElement): Boolean =
    findMaxReference(element).isDefined

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    findMaxReference(element) match {
      case Some(maxReference) =>
        //Example: in code `val x: a.b.c = ???` the same range includes both reference element and type element (parent of the ref)
        //We need to adjust types for the type element, not the ref element
        val elementsWithSameRange = ScalaPsiUtil.getElementsRange(maxReference, maxReference)
        TypeAdjuster.adjustFor(elementsWithSameRange)
      case _ =>
    }
  }

  private def findMaxReference(element: PsiElement): Option[PsiElement] = {
    val leafOrRef = element.withParentsInFile
      .takeWhile(_.is[LeafPsiElement, ScReference])
      .lastOption
    val ref = leafOrRef.filter(_.is[ScReference])
    val result = ref.filter(ref => ref.parentOfType[ScImportExpr].isEmpty)
    result
  }
}
