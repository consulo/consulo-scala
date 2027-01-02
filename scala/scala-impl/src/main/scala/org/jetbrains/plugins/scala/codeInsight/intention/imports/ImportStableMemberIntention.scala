package org.jetbrains.plugins.scala.codeInsight.intention.imports

import org.jetbrains.plugins.scala.api.ScalaFileType
import org.jetbrains.plugins.scala.api.ScalaLanguage
import consulo.language.Language
import consulo.language.editor.intention.ElementIntentionTool
import consulo.language.editor.intention.IntentionContext
import consulo.language.editor.intention.IntentionExample
import consulo.scala.localize.ScalaIntentionLocalize
import java.util
import consulo.annotation.component.ExtensionImpl

import consulo.localize.LocalizeValue
import consulo.project.Project
import consulo.language.psi.{PsiElement, PsiNamedElement}
import com.intellij.java.language.psi.PsiMethod
import consulo.language.psi.scope.LocalSearchScope
import consulo.language.psi.search.ReferencesSearch
import consulo.language.psi.util.PsiTreeUtil
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.codeInsight.intention.imports.ImportMembersUtil._
import org.jetbrains.plugins.scala.codeInsight.intention.imports.ImportStableMemberIntention.{checkReference, invokeOn}
import org.jetbrains.plugins.scala.extensions._
import org.jetbrains.plugins.scala.lang.psi.ScImportsHolder
import org.jetbrains.plugins.scala.lang.psi.api.base.ScReference

@ExtensionImpl
class ImportStableMemberIntention extends ElementIntentionTool {
  override def getId: String = "scala.ImportStableMemberIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupImport())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.importStableMemberDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.importStableMemberBefore(), ScalaIntentionLocalize.importStableMemberAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaBundle.message("family.name.import.member.with.stable.path"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue = element.getParent match {
    case refAtCaret: ScReference =>
      if (checkReference(refAtCaret)) LocalizeValue.of(ScalaBundle.message("import.stable.member", refAtCaret.refName)) else null
    case _ =>
      null
  }

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    val project = context.project
    val refAtCaret = PsiTreeUtil.getParentOfType(element, classOf[ScReference])
    invokeOn(refAtCaret)(using project)
  }
}

object ImportStableMemberIntention {
  def invokeOn(ref: ScReference)(implicit project: Project): Unit = {
    if (ref == null || !checkReference(ref)) return
    val element = ref.resolve() match {
      case constructor: PsiMethod if constructor.isConstructor => constructor.containingClass
      case e => e
    }

    element match {
      case named: PsiNamedElement =>
        val importHolder = ScImportsHolder(ref)
        val usages = ReferencesSearch.search(named, new LocalSearchScope(importHolder)).findAll()
        sorted(usages, isQualifier = false).foreach {
          case usage: ScReference if checkReference(usage) => replaceAndBind(usage, named.name, named)
          case _ =>
        }
      case _ =>
    }
  }

  private def checkReference(ref: ScReference): Boolean = {
    !isPackagingName(ref) && !isInImport(ref) && resolvesToStablePath(ref) && hasQualifier(ref)
  }
}
