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

import consulo.language.editor.util.LanguageUndoUtil
import consulo.application.dumb.DumbAware
import consulo.language.psi.PsiElement
import consulo.language.psi.util.PsiTreeUtil
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.extensions._
import org.jetbrains.plugins.scala.lang.psi.api.base.ScStableCodeReference
import org.jetbrains.plugins.scala.lang.psi.api.base.types.{ScParameterizedTypeElement, ScParenthesisedTypeElement, ScTypeArgs}
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory.createTypeElementFromText

/** Converts type element `@@[A, B]` to `(A @@ B)` */
@ExtensionImpl
class ConvertToInfixIntention extends ElementIntentionTool with DumbAware {
  override def getId: String = "scala.ConvertToInfixIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupType())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.convertToInfixDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.convertToInfixBefore(), ScalaIntentionLocalize.convertToInfixAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaBundle.message("family.name.use.infix.type.syntax"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (isAvailable(element)) getName else null

  private def isAvailable(element: PsiElement): Boolean = {
    element match {
      case Parent((ref: ScStableCodeReference) & Parent(Parent(param: ScParameterizedTypeElement)))
       if param.typeArgList.typeArguments.size == 2 && !ref.refName.forall(_.isLetterOrDigit)  => true
      case _ => false
    }
  }

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    if (element == null || !element.isValid) return
    val paramTypeElement: ScParameterizedTypeElement = PsiTreeUtil.getParentOfType(element, classOf[ScParameterizedTypeElement], false)
    val Seq(targ1, targ2) = paramTypeElement.typeArgList.typeArguments
    val needParens = paramTypeElement.getParent match {
      case _: ScTypeArgs | _: ScParenthesisedTypeElement => false
      case _ => true
    }
    val newTypeText = Seq(targ1, paramTypeElement.typeElement, targ2).map(_.getText).mkString(" ").parenthesize(needParens)
    val newTypeElement = createTypeElementFromText(newTypeText, element)(using element)
    if (paramTypeElement.isValid) {
      val replaced = try {
        paramTypeElement.replace(newTypeElement)
      } catch {
        case npe: NullPointerException =>
          throw new RuntimeException("Unable to replace: %s with %s".format(paramTypeElement, newTypeText), npe)
      }
      LanguageUndoUtil.markPsiFileForUndo(replaced.getContainingFile)
    }
  }
}
