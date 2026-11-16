package org.jetbrains.plugins.scala.codeInsight.intention.matcher

import consulo.annotation.component.ExtensionImpl
import consulo.language.editor.intention.IntentionMetaData

import consulo.localize.LocalizeValue
import consulo.language.editor.FileModificationService
import consulo.language.editor.intention.PsiElementBaseIntentionAction
import org.jetbrains.plugins.scala.compat.codeInsight.intention.preview.IntentionPreviewInfo
import consulo.codeEditor.Editor
import consulo.fileEditor.history.IdeDocumentHistory
import consulo.project.Project
import consulo.language.psi.{PsiDocumentManager, PsiElement, PsiFile}
import org.apache.commons.lang3.StringUtils
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.extensions.{ObjectExt, _}
import org.jetbrains.plugins.scala.lang.psi.ScalaPsiUtil
import org.jetbrains.plugins.scala.lang.psi.api.base.ScReference
import org.jetbrains.plugins.scala.lang.psi.api.base.patterns.{ScPattern, ScTypePattern, ScTypedPatternLike}
import org.jetbrains.plugins.scala.lang.psi.api.base.types.ScTypeElement
import org.jetbrains.plugins.scala.lang.psi.api.toplevel.typedef.ScClass
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory.createPatternFromText
import org.jetbrains.plugins.scala.lang.psi.types.api.TupleType
import org.jetbrains.plugins.scala.lang.psi.types.{Context, ScType, ScTypeExt}

/**
  * Expands reference or wildcard pattern to a constructor/tuple pattern.
  */
// TODO avoid name clashes, avoid more FQNs with adjustTypes.
@ExtensionImpl
@IntentionMetaData(ignoreId = "scala.ExpandPatternIntention", fileExtensions = Array("scala"), categories = Array("Scala", "Pattern matching"))
class ExpandPatternIntention extends PsiElementBaseIntentionAction {
  def getFamilyName: String = ScalaBundle.message("family.name.expand.to.constructor.pattern")

  override def isAvailable(project: Project, editor: Editor, element: PsiElement): Boolean = {
    findReferencePattern(element) match {
      case Some((_, newPatternText)) =>
        setText(LocalizeValue.of(ScalaBundle.message("expand.to.new.pattern", StringUtils.abbreviate(newPatternText, 25))))
        true
      case _ => false
    }
  }

  override def invoke(project: Project, editor: Editor, element: PsiElement): Unit = {
    findReferencePattern(element) match {
      case Some((origPattern, newPatternText)) =>
        PsiDocumentManager.getInstance(project).commitAllDocuments()
        if (!FileModificationService.getInstance.prepareFileForWrite(element.getContainingFile)) return
        IdeDocumentHistory.getInstance(project).includeCurrentPlaceAsChangePlace()
        val newPattern = createPatternFromText(newPatternText, element)(using element.getManager)
        val replaced = origPattern.replace(newPattern)
        ScalaPsiUtil.adjustTypes(replaced)
      case None =>
    }
  }

  def generatePreview(project: Project, editor: Editor, file: PsiFile): IntentionPreviewInfo = {
    val element = file.findElementAt(editor.getCaretModel.getOffset)
    findReferencePattern(element) match {
      case Some((origPattern, newPatternText)) =>
        val newPattern = createPatternFromText(newPatternText, element)(using element.getManager)
        val replaced = origPattern.replace(newPattern)
        ScalaPsiUtil.adjustTypes(replaced)
        IntentionPreviewInfo.DIFF
      case _ => IntentionPreviewInfo.EMPTY
    }
  }

  private def findReferencePattern(element: PsiElement): Option[(ScPattern, String)] = {
    implicit val context: Context = Context(element)

    element.parents
      .takeWhile(_.is[ScPattern, ScTypeElement, ScTypePattern, ScReference])
      .flatMap {
        case typedPattern@ScTypedPatternLike.withNameId(typePattern, nameId) =>
          val patText = typePattern.typeElement
            .`type`().toOption
            .flatMap(nestedPatternText)

          patText.map { patText =>
            nameId.getText match {
              case "_"  => (typedPattern, patText)
              case name => (typedPattern, s"$name@$patText")
            }
          }
        case _ => None
      }
      .nextOption()
  }

  private def nestedPatternText(expectedType: ScType)(implicit context: Context): Option[String] = {
    expectedType match {
      case TupleType(comps) =>
        import org.jetbrains.plugins.scala.lang.refactoring.namesSuggester.NameSuggester.suggestNamesByType
        val names = comps.map(t => suggestNamesByType(t).head)
        val tuplePattern = names.mkParenString
        Some(tuplePattern)
      case _ =>
        expectedType.extractDesignated(expandAliases = true) match {
          case Some(cls: ScClass) if cls.isCase => // TODO: SCALA 3 has enum classes, which should work here, too
            cls.constructor match {
              case Some(primaryConstructor) =>
                val parameters = primaryConstructor.effectiveFirstParameterSection
                val constructorParams = parameters.map(_.name).mkParenString
                Some(cls.qualifiedName + constructorParams)
              case None => None
            }
          case _ => None
        }
    }
  }
}
