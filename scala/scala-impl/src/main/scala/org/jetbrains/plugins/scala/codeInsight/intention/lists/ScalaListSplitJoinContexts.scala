package org.jetbrains.plugins.scala.codeInsight.intention.lists

import consulo.annotation.component.ExtensionImpl
import consulo.document.util.TextRange
import consulo.language.Language
import consulo.language.codeStyle.{CodeStyle, CommonCodeStyleSettings}
import consulo.language.editor.action.list.{CommaListSplitJoinContext, JoinOrSplit, ListWithElements}
import consulo.language.psi.PsiElement
import consulo.language.psi.util.PsiTreeUtil
import consulo.localize.LocalizeValue
import consulo.util.lang.Pair
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.api.ScalaLanguage
import org.jetbrains.plugins.scala.extensions.Parent
import org.jetbrains.plugins.scala.lang.formatting.settings.ScalaCodeStyle
import org.jetbrains.plugins.scala.lang.formatting.settings.ScalaCodeStyleSettings
import org.jetbrains.plugins.scala.lang.psi.api.base.ScConstructorInvocation
import org.jetbrains.plugins.scala.lang.psi.api.base.types.{ScTupleTypeElement, ScTypeArgs}
import org.jetbrains.plugins.scala.lang.psi.api.expr.{ScArgumentExprList, ScBlock, ScMethodCall, ScTuple}
import org.jetbrains.plugins.scala.lang.psi.api.statements.params.{ScParameterClause, ScTypeParamClause}
import org.jetbrains.plugins.scala.lang.psi.api.toplevel.templates.ScExtendsBlock

import java.util
import scala.jdk.CollectionConverters.SeqHasAsJava

sealed abstract class AbstractScalaSplitJoinContext extends CommaListSplitJoinContext {
  protected def kind: String

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  protected def getCommonSettings(element: PsiElement): CommonCodeStyleSettings =
    CodeStyle.getLanguageSettings(element.getContainingFile)

  protected def getScalaSettings(element: PsiElement): ScalaCodeStyleSettings =
    ScalaCodeStyleSettings.getInstance(element.getProject)

  override def needHeadBreak(data: ListWithElements, firstElement: PsiElement, mode: JoinOrSplit): Boolean =
    mode == JoinOrSplit.SPLIT

  override def needTailBreak(data: ListWithElements, lastElement: PsiElement, mode: JoinOrSplit): Boolean =
    mode == JoinOrSplit.SPLIT

  override final def getJoinText(data: ListWithElements): LocalizeValue =
    LocalizeValue.of(ScalaBundle.message("intention.family.put.on.one.line", kind))

  override final def getSplitText(data: ListWithElements): LocalizeValue =
    LocalizeValue.of(ScalaBundle.message("intention.family.put.on.separate.lines", kind))

  protected def getParentOfTypeWithinBlock[T <: PsiElement](element: PsiElement, clazz: Class[T]): T =
    PsiTreeUtil.getParentOfType(element, clazz, false, classOf[ScBlock], classOf[ScExtendsBlock])
}

@ExtensionImpl
final class ScalaSplitJoinArgumentsContext extends AbstractScalaSplitJoinContext {
  override val kind: String = "arguments"

  override def extractData(element: PsiElement): ListWithElements = {
    val list = getParentOfTypeWithinBlock(element, classOf[ScArgumentExprList])
    list match {
      case Parent(_: ScMethodCall | _: ScConstructorInvocation) =>
        new ListWithElements(list, list.exprs.asJava)
      case _ => null
    }
  }

  override def needHeadBreak(data: ListWithElements, firstElement: PsiElement, mode: JoinOrSplit): Boolean =
    mode == JoinOrSplit.SPLIT &&
      getScalaSettings(firstElement).CALL_PARAMETERS_NEW_LINE_AFTER_LPAREN != ScalaCodeStyle.NO_NEW_LINE

  override def needTailBreak(data: ListWithElements, lastElement: PsiElement, mode: JoinOrSplit): Boolean =
    mode == JoinOrSplit.SPLIT && getCommonSettings(lastElement).CALL_PARAMETERS_RPAREN_ON_NEXT_LINE
}

@ExtensionImpl(order = "after ScalaSplitJoinArgumentsContext")
final class ScalaSplitJoinParametersContext extends AbstractScalaSplitJoinContext {
  override val kind: String = "parameters"

  override def extractData(element: PsiElement): ListWithElements = {
    val clause = getParentOfTypeWithinBlock(element, classOf[ScParameterClause])
    if (clause != null)
      new ListWithElements(clause, clause.parameters.asJava)
    else
      null
  }

  override def needHeadBreak(data: ListWithElements, firstElement: PsiElement, mode: JoinOrSplit): Boolean =
    mode == JoinOrSplit.SPLIT && getCommonSettings(firstElement).METHOD_PARAMETERS_LPAREN_ON_NEXT_LINE

  override def needTailBreak(data: ListWithElements, lastElement: PsiElement, mode: JoinOrSplit): Boolean =
    mode == JoinOrSplit.SPLIT && getCommonSettings(lastElement).METHOD_PARAMETERS_RPAREN_ON_NEXT_LINE
}

@ExtensionImpl(order = "after ScalaSplitJoinParametersContext")
final class ScalaSplitJoinTupleTypesContext extends AbstractScalaSplitJoinContext {
  override val kind: String = "tuple type elements"

  override def extractData(element: PsiElement): ListWithElements = {
    val tupleType = getParentOfTypeWithinBlock(element, classOf[ScTupleTypeElement])
    if (tupleType != null)
      new ListWithElements(tupleType, tupleType.components.asJava)
    else
      null
  }

  /* Workaround to properly handle line breaks after `(` when joining lines.
   * Since tuple type components are not direct children of ScTupleTypeElement
   * and firstElement.prevSibling is null.
   */
  override protected def addHeadReplacementsForJoining(data: ListWithElements,
                                                       replacements: util.List[Pair[TextRange, String]],
                                                       firstElement: PsiElement): Unit =
    data.getList match {
      case tupleType: ScTupleTypeElement =>
        super.addHeadReplacementsForJoining(data, replacements, tupleType.typeList)
      case _ =>
    }

  /* Workaround to properly handle line breaks before `)` when joining lines.
   * Since tuple type components are not direct children of ScTupleTypeElement
   * and lastElement.nextSibling is null.
   */
  override protected def addTailReplacementsForJoining(data: ListWithElements,
                                                       replacements: util.List[Pair[TextRange, String]],
                                                       lastElement: PsiElement): Unit =
    data.getList match {
      case tupleType: ScTupleTypeElement =>
        super.addTailReplacementsForJoining(data, replacements, tupleType.typeList)
      case _ =>
    }
}

@ExtensionImpl(order = "after ScalaSplitJoinTupleTypesContext")
final class ScalaSplitJoinTuplesContext extends AbstractScalaSplitJoinContext {
  override val kind: String = "tuple elements"

  override def extractData(element: PsiElement): ListWithElements = {
    val tuple = getParentOfTypeWithinBlock(element, classOf[ScTuple])
    if (tuple != null)
      new ListWithElements(tuple, tuple.exprs.asJava)
    else
      null
  }
}

@ExtensionImpl(order = "after ScalaSplitJoinTuplesContext")
final class ScalaSplitJoinTypeArgumentsContext extends AbstractScalaSplitJoinContext {
  override val kind: String = "type arguments"

  override def extractData(element: PsiElement): ListWithElements = {
    val list = getParentOfTypeWithinBlock(element, classOf[ScTypeArgs])
    if (list != null)
      new ListWithElements(list, list.typeArguments.asJava)
    else
      null
  }
}

@ExtensionImpl(order = "after ScalaSplitJoinTypeArgumentsContext")
final class ScalaSplitJoinTypeParametersContext extends AbstractScalaSplitJoinContext {
  override val kind: String = "type parameters"

  override def extractData(element: PsiElement): ListWithElements = {
    val clause = getParentOfTypeWithinBlock(element, classOf[ScTypeParamClause])
    if (clause != null)
      new ListWithElements(clause, clause.typeParameters.asJava)
    else
      null
  }
}
