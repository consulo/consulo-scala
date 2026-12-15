package org.jetbrains.plugins.scala.annotator.gutter

import consulo.navigation.NavigationRunner
import consulo.annotation.component.ExtensionImpl
import consulo.language.Language
import consulo.language.editor.action.GotoSuperActionHander
import org.jetbrains.plugins.scala.api.ScalaLanguage

import consulo.application.Application
import consulo.language.editor.ui.navigation.PsiTargetNavigationService
import consulo.localize.LocalizeValue
import consulo.language.psi.util.EditSourceUtil
import consulo.codeEditor.Editor
import consulo.project.Project
import consulo.language.psi.{NavigatablePsiElement, PsiElement, PsiFile}
import com.intellij.java.language.psi.PsiClass
import consulo.language.psi.resolve.PsiElementProcessor
import org.jetbrains.annotations.Nls
import org.jetbrains.plugins.scala.{ScalaBundle, ScalaCodeInsightActionHandler}
import org.jetbrains.plugins.scala.extensions._
import org.jetbrains.plugins.scala.lang.psi.ScalaPsiUtil
import org.jetbrains.plugins.scala.lang.psi.api.statements._
import org.jetbrains.plugins.scala.lang.psi.api.toplevel.ScTypedDefinition
import org.jetbrains.plugins.scala.lang.psi.api.toplevel.typedef.{ScObject, ScTemplateDefinition}

import java.util.function.Supplier
import java.{util => ju}
import scala.collection.immutable.ArraySeq
import scala.collection.mutable

@ExtensionImpl
class ScalaGoToSuperActionHandler extends ScalaCodeInsightActionHandler with GotoSuperActionHander {
  override def getLanguage: Language = ScalaLanguage.INSTANCE


  override def startInWriteAction: Boolean = false

  override def invoke(project: Project, editor: Editor, file: PsiFile): Unit = {
    val offset = editor.getCaretModel.getOffset
    val (superClasses, superSignatureElements) = ScalaGoToSuperActionHandler.findSuperElements(file, offset)

    def popupChooser(superElements: Seq[PsiElement], @Nls title: String): Unit = {
      val processor: PsiElementProcessor[PsiElement] = (element: PsiElement) => {
        val descriptor = EditSourceUtil.getDescriptor(element)
        if (descriptor != null) {
          NavigationRunner.navigate(project, descriptor, true)
        }
        true
      }
      val targets: Supplier[ju.Collection[PsiElement]] = () => ju.List.of(superElements*)
      Application.get().getInstance(classOf[PsiTargetNavigationService])
        .newNavigator[PsiElement](targets)
        .presentationProvider(ScalaMarkerType.newPresentationProvider)
        .title(LocalizeValue.of(title))
        .processor(processor)
        .navigate(editor, project)
    }

    (superClasses, superSignatureElements) match {
      case (Seq(), Seq()) =>
      case (Seq(c: NavigatablePsiElement), Seq()) if c.calcNavigateOptions().canNavigate => NavigationRunner.navigate(project, c, true)
      case (Seq(), Seq(c: NavigatablePsiElement)) if c.calcNavigateOptions().canNavigate => NavigationRunner.navigate(project, c, true)
      case (superClassElems, Seq()) =>
        popupChooser(superClassElems, ScalaBundle.message("goto.super.class.chooser.title"))
      case (Seq(), superSigElems) =>
        popupChooser(superSigElems, ScalaBundle.message("goto.super.member.chooser.title"))
      case (superClassElems, superSigElems) =>
        popupChooser(superClassElems ++ superSigElems, ScalaBundle.message("goto.super.class.or.member.chooser.title"))
    }
  }
}

private object ScalaGoToSuperActionHandler {
  def findSuperElements(file: PsiFile, offset: Int): (Seq[PsiElement], Seq[PsiElement]) = {
    var element = file.findElementAt(offset)
    def test(e: PsiElement): Boolean = e match {
      case _: ScTemplateDefinition | _: ScFunction | _: ScValue
           | _: ScVariable | _: ScTypeAlias | _: ScObject => true
      case _ => false
    }
    while (element != null && !test(element)) element = element.getParent

    def templateSupers(template: ScTemplateDefinition): ArraySeq[PsiElement] = {
      def ignored = Set("java.lang.Object", "scala.Any", "scala.AnyRef", "scala.AnyVal")
      val supers = template.supers.iterator.filterNot((x: PsiClass) => ignored.contains(x.qualifiedName))
      supers.distinct.to(ArraySeq)
    }

    // TODO refactor a bit more.
    def declaredElementHolderSupers(d: ScDeclaredElementsHolder): ArraySeq[PsiElement] = {
      var el = file.findElementAt(offset)
      val elOrig = el
      while (el != null && !(el.is[ScTypedDefinition] && el != elOrig)) el = el.getParent
      val elements = d.declaredElements
      if (elements.isEmpty) return ArraySeq.empty
      val superElems =
        if (el != null && elements.contains(el.asInstanceOf[ScTypedDefinition])) {
          ScalaPsiUtil.superValsSignatures(el.asInstanceOf[ScTypedDefinition], withSelfType = true)
        } else ScalaPsiUtil.superValsSignatures(elements.head, withSelfType =  true)
      val namedSuperElems = superElems.iterator.flatMap(_.namedElement match {
        case n: NavigatablePsiElement => Some(n)
        case _ => None
      })

      namedSuperElems.distinct.to(ArraySeq)
    }

    element match {
      case x: ScObject =>
        (templateSupers(x), declaredElementHolderSupers(x) ++ ScalaPsiUtil.superTypeMembers(x))
      case template: ScTemplateDefinition =>
        (templateSupers(template), ScalaPsiUtil.superTypeMembers(template))
      case func: ScFunction =>
        val superElems: Seq[NavigatablePsiElement] = func.superSignaturesIncludingSelfType.flatMap(_.namedElement match {
          case n: NavigatablePsiElement => Some(n)
          case _ => None
        })
        val supers = mutable.HashSet[NavigatablePsiElement](superElems*)
        (Seq(), supers.toSeq)
      case d: ScDeclaredElementsHolder =>
        (Seq(), declaredElementHolderSupers(d))
      case d: ScTypeAlias =>
        val superTypeMembers = ScalaPsiUtil.superTypeMembers(d, withSelfType = true)
        (Seq(), superTypeMembers)
      case _ => (Seq.empty, Seq.empty) //Case class synthetic companion object could also implement a value member.
    }
  }
}
