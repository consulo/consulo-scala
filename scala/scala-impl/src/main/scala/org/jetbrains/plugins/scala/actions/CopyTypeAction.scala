package org.jetbrains.plugins.scala.actions

import consulo.annotation.component.ActionImpl
import consulo.annotation.component.ActionParentRef
import consulo.annotation.component.ActionRef
import consulo.annotation.component.ActionRefAnchor
import consulo.ui.ex.action.{ActionUpdateThread, AnAction, AnActionEvent, AnActionWithAsyncUpdate, AnActionWithSyncUpdate}
import consulo.language.editor.CommonDataKeys
import consulo.codeEditor.{Editor, EditorKeys}
import consulo.ui.ex.CopyPasteManager
import consulo.project.Project
import consulo.language.editor.util.PsiUtilBase
import consulo.language.psi.{PsiComment, PsiElement, PsiWhiteSpace}
import consulo.module.extension.ModuleExtensionHelper
import consulo.ui.ex.action.coroutine.ActionSafeReadLock
import consulo.util.concurrent.coroutine.Coroutine
import org.jetbrains.annotations.Nullable
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.actions.utils.TaskRunnerWithLoadingProgress
import org.jetbrains.plugins.scala.extensions.{ObjectExt, Parent, PsiElementExt}
import org.jetbrains.plugins.scala.lang.psi.api.expr.{MethodInvocation, ScExpression, ScGenericCall, ScParenthesisedExpr, ScUnderscoreSection}
import org.jetbrains.plugins.scala.lang.psi.api.statements.ScFunction
import org.jetbrains.plugins.scala.lang.psi.api.toplevel.typedef.ScTypeDefinition
import org.jetbrains.plugins.scala.lang.psi.api.{InvocationDetails, InvocationDetailsOwner, ScalaFile, ScalaPsiElement}
import org.jetbrains.plugins.scala.lang.psi.types.nonvalue.ScTypePolymorphicType
import org.jetbrains.plugins.scala.lang.psi.types.recursiveUpdate.ScSubstitutor
import org.jetbrains.plugins.scala.lang.psi.types.result.{TypeResult, Typeable}
import org.jetbrains.plugins.scala.lang.psi.types.{Context, ScTypeExt, TypePresentationContext}
import org.jetbrains.plugins.scala.project.extension.ScalaModuleExtension

import scala.annotation.tailrec

@ActionImpl(id = "Scala.CopyType", parents = Array(new ActionParentRef(value = new ActionRef(id = "Copy.Paste.Special"), anchor = ActionRefAnchor.AFTER, relatedToAction = new ActionRef(id = "CopyReference"))))
final class CopyTypeAction extends AnAction(ScalaBundle.message("copy.scala.type")) with AnActionWithAsyncUpdate {
  override def updateAsync(e: AnActionEvent): Coroutine[_, _] = {
    ActionSafeReadLock.apply(e, p => {
      val project = e.getData(Project.KEY);
      p.setEnabledAndVisible(ModuleExtensionHelper.getInstance(project).hasModuleExtension(classOf[ScalaModuleExtension]))
    }, p => {
      p.setVisible(isInScalaFile(e))

      val typeableElement = getSelectedTypeableElement(e)
      p.setEnabled(typeableElement.isDefined)
    }).toCoroutine;
  }

  override def actionPerformed(event: AnActionEvent): Unit = {
    val project = event.getData(Project.KEY)
    if (project == null)
      return

    val editor = event.getData(Editor.KEY)
    if (editor == null)
      return

    TaskRunnerWithLoadingProgress.runSingleInstanceActionTask[Option[String]](
      project = project,
      backgroundDataSupplier = () => {
        val typeableElement = getSelectedTypeableElement(event)
        for {
          element <- typeableElement
          typeText <- getElementTypePresentation(element)
        } yield typeText
      },
      uiDataConsumer = typeTextOpt => {
        typeTextOpt.foreach { text =>
          CopyPasteManager.getInstance.setText(text)
        }
      },
      progressTitle = ScalaBundle.message("calculating.type"),
      editor = editor,
      cancelOnScrolling = false,
      originalAction = this
    )
  }

  private def isInScalaFile(e: AnActionEvent): Boolean = {
    val context = e.getDataContext
    val project: Project = context.getData(Project.KEY)
    val editor: Editor = context.getData(EditorKeys.EDITOR_SNAPSHOT)

    if (project == null || editor == null) false
    else {
      val file = PsiUtilBase.getPsiFileInEditor(editor, project)
      file.is[ScalaFile]
    }
  }

  // can involve heavy resolution in complex code bases
  private def getElementTypePresentation(element: ScalaPsiElement & Typeable): Option[String] = {
    val typeResult = element match {
      case expr: ScExpression =>
        getExpressionType(expr)
      case _ =>
        element.`type`()
    }
    typeResult.toOption.map { typ =>
      implicit val tpc: TypePresentationContext = TypePresentationContext(element)
      implicit val context: Context = Context(element)

      val typeProcessed = typ.removeAliasDefinitions().tryExtractDesignatorSingleton

      typeProcessed.presentableText
    }
  }

  private def getExpressionType(expr: ScExpression): TypeResult = {
    val inferredType = for {
      poly <- expr.getNonValueType(ignoreBaseType = true).toOption.collect {
        case poly: ScTypePolymorphicType => poly
      }
      invocation <- findInvocation(expr)
    } yield {
      val arguments = invocation.argumentClauses.collect {
        case clause: InvocationDetails.TypeClause => clause.arguments
      }.flatten
      val substitutor = ScSubstitutor.bind(arguments.map(_.parameter), arguments.map(_.tpe))
      // Substitute before converting to a value type, which would otherwise erase the type parameters.
      substitutor(poly.internalType).inferValueType
    }
    inferredType.fold(expr.getTypeWithoutImplicits(ignoreBaseType = true))(Right(_))
  }

  @tailrec
  private def findInvocation(expr: ScExpression): Option[InvocationDetails] = {
    val details = expr.asOptionOf[ScExpression & InvocationDetailsOwner].flatMap(_.invocationDetails)
    if (details.isDefined) details
    else expr.getContext match {
      case call: MethodInvocation if call.getInvokedExpr == expr => findInvocation(call)
      case call: ScGenericCall if call.referencedExpr == expr => findInvocation(call)
      case parens: ScParenthesisedExpr => findInvocation(parens)
      case section: ScUnderscoreSection if section.bindingExpr.contains(expr) => findInvocation(section)
      case _ => None
    }
  }

  private def getSelectedTypeableElement(e: AnActionEvent): Option[ScalaPsiElement & Typeable] = {
    val context = e.getDataContext
    implicit val project: Project = context.getData(CommonDataKeys.PROJECT)
    implicit val editor: Editor = context.getData(CommonDataKeys.EDITOR)

    if (project == null || editor == null)
      return None

    val file = PsiUtilBase.getPsiFileInEditor(editor, project) match {
      case file: ScalaFile => file
      case _ =>
        return None
    }
    val selectionModel = editor.getSelectionModel
    val startOffset = selectionModel.getSelectionStart
    val endOffset = selectionModel.getSelectionEnd

    getSelectedTypeableElement(startOffset, endOffset, file)
  }

  private def getSelectedTypeableElement(start: Int, end: Int, file: ScalaFile): Option[ScalaPsiElement & Typeable] = {
    @tailrec
    @Nullable
    def skipWsAndCommend(@Nullable e: PsiElement, next: PsiElement => PsiElement): PsiElement = e match {
      case _: PsiWhiteSpace | _: PsiComment => skipWsAndCommend(next(e), next)
      case _ => e
    }

    val fixedStartIndex = if (start == file.getTextLength && start > 0) start - 1 else start
    val startElement = skipWsAndCommend(file.findElementAt(fixedStartIndex), _.getNextSibling)
    val fixedEndIndex = if (end > fixedStartIndex) end - 1 else end
    val endElement = skipWsAndCommend(file.findElementAt(fixedEndIndex), _.getPrevSibling)

    if (startElement == null || endElement == null) {
      return None
    }

    @tailrec
    def findTypeableParentElement(@Nullable e: PsiElement): Option[ScalaPsiElement & Typeable] = {
      if (e == null) {
        return None
      }

      if (e.startOffset < startElement.startOffset && e.endOffset > endElement.endOffset) {
        return None
      }

      if (e.endOffset >= endElement.startOffset) {
        e match {
          case e: (ScalaPsiElement & Typeable)  =>
            return Some(e)
          case Parent(p: ScTypeDefinition) if p.nameId == e =>
            return Some(p)
          case Parent(f: ScFunction) if f.nameId == e =>
            return Some(f)
          case _ =>
        }
      }

      findTypeableParentElement(e.getParent)
    }


    findTypeableParentElement(startElement)
  }
}

object CopyTypeAction {
  val ActionId: String = "Scala.CopyType"
}
