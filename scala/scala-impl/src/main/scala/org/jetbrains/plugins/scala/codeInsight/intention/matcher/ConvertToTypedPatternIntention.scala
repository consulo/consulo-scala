package org.jetbrains.plugins.scala.codeInsight.intention.matcher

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
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.extensions._
import org.jetbrains.plugins.scala.lang.psi.ScalaPsiUtil
import org.jetbrains.plugins.scala.lang.psi.api.base.ScStableCodeReference
import org.jetbrains.plugins.scala.lang.psi.api.base.patterns.ScExtractorPattern.ExtractorTarget
import org.jetbrains.plugins.scala.lang.psi.api.base.patterns.{ScConstructorPattern, ScExtractorPattern}
import org.jetbrains.plugins.scala.lang.psi.api.toplevel.typedef.{ScClass, ScObject}
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory.createPatternFromText
import org.jetbrains.plugins.scala.lang.psi.types.{Context, ScalaType, TypePresentationContext}
import org.jetbrains.plugins.scala.lang.refactoring.namesSuggester.NameSuggester

@ExtensionImpl
class ConvertToTypedPatternIntention extends ElementIntentionTool {
  override def getId: String = "scala.ConvertToTypedPatternIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupPatternMatching())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.convertToTypedPatternDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.convertToTypedPatternBefore(), ScalaIntentionLocalize.convertToTypedPatternAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaBundle.message("convert.to.typed.pattern"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue =
    if (isAvailable(element)) getName else null

  private def isAvailable(element: PsiElement): Boolean = {
    element match {
      case Parent((_: ScStableCodeReference) & Parent(_: ScConstructorPattern)) => true

      case _ => false
    }
  }

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    implicit val tpc: TypePresentationContext = TypePresentationContext(element)
    implicit val context: Context = Context(element)

    val codeRef = element.getParent.asInstanceOf[ScStableCodeReference]
    val constrPattern = codeRef.getParent.asInstanceOf[ScExtractorPattern]
    val name = constrPattern.targetFor(constrPattern.expectedType) match {
      case Some(target: ExtractorTarget.Unapply) =>
        // TODO follow aliases
        target.resolveResult.parentElement match {
          case Some(obj: ScObject) =>
            ScalaPsiUtil.getCompanionModule(obj) match {
              case Some(cls: ScClass) =>
                val tpe = ScalaType.designator(cls)
                val names = NameSuggester.suggestNamesByType(tpe)
                names.head
              case _ => "value"
            }
          case _ => "value"
        }
      case _ => "value"
    }
    val typeText = constrPattern.`type`().toOption.fold(codeRef.getText)(_.presentableText)
    constrPattern.replace(createPatternFromText(s"$name: $typeText", element)(using codeRef.getManager))
  }
}
