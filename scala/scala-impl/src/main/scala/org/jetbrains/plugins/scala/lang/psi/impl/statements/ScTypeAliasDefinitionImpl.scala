package org.jetbrains.plugins.scala.lang.psi.impl.statements

import consulo.util.concurrent.coroutine.Coroutine
import consulo.navigation.{Navigatable, NavigationRequest, NavigationResult}
import consulo.localize.LocalizeValue

import consulo.ui.image.Image
import consulo.language.psi.util.EditSourceUtil
import consulo.language.ast.ASTNode
import consulo.navigation.ItemPresentation
import com.intellij.java.language.psi.PsiClass
import consulo.language.psi.{PsiElement, PsiNamedElement}
import consulo.language.ast.IElementType
import consulo.language.psi.util.PsiTreeUtil.getNextSiblingOfType
import org.jetbrains.plugins.scala.extensions.{ObjectExt, PsiNamedElementExt, ifReadAllowed}
import org.jetbrains.plugins.scala.icons.Icons
import org.jetbrains.plugins.scala.lang.lexer.ScalaTokenTypes
import org.jetbrains.plugins.scala.lang.lexer.ScalaTokenTypes.{tLOWER_BOUND, tUPPER_BOUND}
import org.jetbrains.plugins.scala.lang.parser.ScalaElementType
import org.jetbrains.plugins.scala.lang.psi.ScalaPsiUtil.hasStablePath
import org.jetbrains.plugins.scala.lang.psi.api.ScalaElementVisitor
import org.jetbrains.plugins.scala.lang.psi.api.base.types.ScTypeElement
import org.jetbrains.plugins.scala.lang.psi.api.statements._
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaPsiElementFactory.createIdentifier
import org.jetbrains.plugins.scala.lang.psi.impl.ScalaStubBasedElementImpl
import org.jetbrains.plugins.scala.lang.psi.impl.toplevel.ScTopLevelStubBasedElement
import org.jetbrains.plugins.scala.lang.psi.impl.toplevel.typedef.ScTypeDefinitionLikeImpl
import org.jetbrains.plugins.scala.lang.psi.stubs.ScTypeAliasStub
import org.jetbrains.plugins.scala.lang.psi.types.api.ParameterizedType
import org.jetbrains.plugins.scala.lang.psi.types.api.designator.{ScDesignatorType, ScProjectionType}


final class ScTypeAliasDefinitionImpl private(stub: ScTypeAliasStub, node: ASTNode)
  extends ScalaStubBasedElementImpl[ScTypeAlias, ScTypeAliasStub](stub, ScalaElementType.TYPE_DEFINITION, node)
    with ScTopLevelStubBasedElement[ScTypeAlias, ScTypeAliasStub]
    with ScTypeAliasDefinition
    with ScTypeDefinitionLikeImpl {

  def this(node: ASTNode) = this(null, node)

  def this(stub: ScTypeAliasStub) = this(stub, null)

  override def nameId: PsiElement = findChildByType[PsiElement](ScalaTokenTypes.tIDENTIFIER) match {
    case null =>
      val name = getGreenStub.getName
      val id = createIdentifier(name)
      if (id == null) {
        throw new AssertionError(s"Id is null. Name: $name. Text: $getText. Parent text: ${getParent.getText}.")
      }
      id.getPsi
    case n => n
  }

  override def lowerTypeElement: Option[ScTypeElement] =
    byPsiOrStub(boundElement(tLOWER_BOUND))(_.lowerBoundTypeElement)

  override def upperTypeElement: Option[ScTypeElement] =
    byPsiOrStub(boundElement(tUPPER_BOUND))(_.upperBoundTypeElement)

  private def boundElement(elementType: IElementType): Option[ScTypeElement] = {
    findLastChildByTypeScala[PsiElement](elementType).flatMap { element =>
      getNextSiblingOfType(element, classOf[ScTypeElement]).toOption
    }
  }

  override def aliasedTypeElement: Option[ScTypeElement] =
    byPsiOrStub(findLastChild[ScTypeElement])(_.typeElement)

  override def navigateAsync(): Coroutine[NavigationRequest, NavigationResult] =
    Navigatable.navigationTo((_: NavigationRequest) => EditSourceUtil.getDescriptor(this))

  override def toString: String = "ScTypeAliasDefinition: " + ifReadAllowed(name)("")

  override protected def baseIcon: Image = Icons.TYPE_ALIAS

  override def getPresentation: ItemPresentation = {
    new ItemPresentation() {
      override def getPresentableText: LocalizeValue = LocalizeValue.of(name)
      override def getIcon(): Image = ScTypeAliasDefinitionImpl.this.getIcon(0)
      override def getLocationString: String = {
        val classFqn = ScTypeAliasDefinitionImpl.this.containingClass.toOption.map(_.qualifiedName)
        val fqn = classFqn.orElse(topLevelQualifier)
        "(" + fqn.getOrElse("") + ")"
      }
    }
  }

  override def getOriginalElement: PsiElement = super[ScTypeAliasDefinition].getOriginalElement

  override protected def acceptScala(visitor: ScalaElementVisitor): Unit = {
    visitor.visitTypeAliasDefinition(this)
  }

  override def isEffectivelyFinal: Boolean = true

  override def aliasExport: Option[PsiNamedElement] = if (!hasStablePath(this)) None else {
    val element = aliasedType.toOption.collect {
      case ScDesignatorType(e) => e
      case ScProjectionType(_, e) => e
      case ParameterizedType(ScDesignatorType(e), _) => e
      case ParameterizedType(ScProjectionType(_, e), _) => e
    }
    element.filter {
      case cls: PsiClass if cls.name == name && isAliasFor(cls) => true
      case _ => false
    }
  }
}
