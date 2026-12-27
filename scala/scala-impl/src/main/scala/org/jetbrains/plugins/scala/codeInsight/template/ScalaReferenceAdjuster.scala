package org.jetbrains.plugins.scala.codeInsight.template

import consulo.annotation.component.ExtensionImpl
import consulo.language.Language

import consulo.language.codeStyle.CodeStyle
import consulo.language.codeStyle.property.CodeStyleValues
import consulo.language.ast.ASTNode
import consulo.project.Project
import com.intellij.java.impl.psi.codeStyle.{JavaCodeStyle, ReferenceAdjuster}
import org.jetbrains.plugins.scala.api.ScalaLanguage
import org.jetbrains.plugins.scala.lang.psi.TypeAdjuster
import org.jetbrains.plugins.scala.lang.psi.api.{ScalaPsiElement, ScalaRecursiveElementVisitor}

import scala.collection.immutable.ArraySeq

@ExtensionImpl
class ScalaReferenceAdjuster extends ReferenceAdjuster {
  override def getLanguage: Language = ScalaLanguage.INSTANCE

  //todo: expression adjuster
  //todo: process returns element, should return element after replacement
  //todo: support useFqInJavadoc
  //todo: support useFqInCode

  override def process(
    element: ASTNode,
    addImports: Boolean,
    incompleteCode: Boolean,
    useFqInJavadoc: Boolean,
    useFqInCode: Boolean
  ): ASTNode = {
    processRange(
      element,
      element.getTextRange.getStartOffset,
      element.getTextRange.getEndOffset,
      addImports,
      incompleteCode,
      useFqInJavadoc,
      useFqInCode
    )
    element
  }

  override def processRange(
    element: ASTNode,
    startOffset: Int,
    endOffset: Int,
    useFqInJavadoc: Boolean,
    useFqInCode: Boolean
  ): Unit = {
    processRange(
      element,
      startOffset,
      endOffset,
      addImports = true,
      incompleteCode = false,
      useFqInJavadoc = useFqInJavadoc,
      useFqInCode = useFqInCode
    )
  }

  def processRange(
    element: ASTNode,
    startOffset: Int,
    endOffset: Int,
    addImports: Boolean,
    incompleteCode: Boolean,
    useFqInJavadoc: Boolean,
    useFqInCode: Boolean
  ): Unit = {
    val psi = element.getPsi
    if (!psi.getLanguage.isKindOf(ScalaLanguage.INSTANCE))
      return

    val elementsToProcess = ArraySeq.newBuilder[ScalaPsiElement]
    val visitor = new ScalaRecursiveElementVisitor {
      override def visitScalaElement(el: ScalaPsiElement): Unit = {
        val range = el.getTextRange
        val isInRange = startOffset <= range.getStartOffset && range.getEndOffset <= endOffset
        if (isInRange) {
          elementsToProcess += el
        }
        else {
          super.visitScalaElement(el)
        }
      }
    }
    psi.accept(visitor)

    TypeAdjuster.adjustFor(elementsToProcess.result(), addImports)
  }

  override def processRange(element: ASTNode, startOffset: Int, endOffset: Int, project: Project): Unit = {
    val style = JavaCodeStyle.of(CodeStyle.getSettings(project))
    processRange(element, startOffset, endOffset, useFqNamesInJavadocAlways(style), style.get(JavaCodeStyle.USE_FQ_CLASS_NAMES).booleanValue)
  }

  override def process(element: ASTNode, addImports: Boolean, incompleteCode: Boolean, project: Project): ASTNode = {
    val style = JavaCodeStyle.of(CodeStyle.getSettings(project))
    process(element, addImports, incompleteCode, useFqNamesInJavadocAlways(style), style.get(JavaCodeStyle.USE_FQ_CLASS_NAMES).booleanValue)
  }

  private def useFqNamesInJavadocAlways(style: CodeStyleValues): Boolean =
    style.get(JavaCodeStyle.CLASS_NAMES_IN_JAVADOC) == JavaCodeStyle.JavadocClassNames.ALWAYS
}
