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
import consulo.language.psi.scope.LocalSearchScope
import consulo.language.psi.search.ReferencesSearch
import consulo.language.psi.util.PsiTreeUtil
import consulo.language.psi.{PsiElement, PsiNamedElement}
import org.jetbrains.plugins.scala.ScalaBundle
import org.jetbrains.plugins.scala.codeInsight.intention.imports.ImportMembersUtil._
import org.jetbrains.plugins.scala.extensions.PsiReferenceEx.resolve
import org.jetbrains.plugins.scala.lang.psi.ScImportsHolder
import org.jetbrains.plugins.scala.lang.psi.api.base.ScReference
import org.jetbrains.plugins.scala.lang.psi.api.toplevel.imports.ScImportExpr
import org.jetbrains.plugins.scala.lang.refactoring.util.ScalaNamesUtil

@ExtensionImpl
class ImportAllMembersIntention extends ElementIntentionTool {
  override def getId: String = "scala.ImportAllMembersIntention"

  override def getLanguage: Language = ScalaLanguage.INSTANCE

  override def getGroupPath: Array[LocalizeValue] = Array(ScalaIntentionLocalize.groupImport())

  override def getDescription: LocalizeValue = ScalaIntentionLocalize.importAllMembersDescription()

  override def getExamples: util.List[IntentionExample] = util.List.of(
    new IntentionExample(ScalaFileType.INSTANCE, ScalaIntentionLocalize.importAllMembersBefore(), ScalaIntentionLocalize.importAllMembersAfter())
  )

  override def getName: LocalizeValue = LocalizeValue.of(ScalaBundle.message("family.name.import.all.members"))

  override protected def getFixName(context: IntentionContext, element: PsiElement): LocalizeValue = element.getParent match {
    case qualAtCaret: ScReference =>
      if (checkQualifier(qualAtCaret)) LocalizeValue.of(ScalaBundle.message("import.all.members.of.reference", qualAtCaret.refName)) else null
    case _ =>
      null
  }

  override protected def applyFix(context: IntentionContext, element: PsiElement): Unit = {
    val project = context.project

    case class RefWithUsage(ref: ScReference, named: PsiNamedElement)

    val qualAtCaret = PsiTreeUtil.getParentOfType(element, classOf[ScReference])
    if (qualAtCaret == null || !checkQualifier(qualAtCaret)) return
    qualAtCaret.resolve() match {
      case named: PsiNamedElement =>
        val importHolder = ScImportsHolder(element)(using project)
        val usages = ReferencesSearch.search(named, new LocalSearchScope(importHolder)).findAll()
        val pathWithWildcard = ScalaNamesUtil.qualifiedName(named).getOrElse(return) + "._"

        val sortedUsages = sorted(usages, isQualifier = true).collect {
          case isQualifierFor(ref@resolve(resolved: PsiNamedElement)) if !isInImport(ref) => RefWithUsage(ref, resolved)
        }

        importHolder.addImportForPath(pathWithWildcard)

        sortedUsages.foreach { element =>
          replaceAndBind(element.ref, element.ref.refName, element.named)
        }
      case _ =>
    }
  }

  private def checkQualifier(qual: ScReference): Boolean = qual match {
    case isQualifierInImport(impExpr: ScImportExpr) =>
      val text = impExpr.getText
      !qual.textMatches(text) && !text.endsWith("_")
    case isQualifierFor(ref) => !isInImport(ref) && resolvesToStablePath(ref)
    case _ => false
  }
}
