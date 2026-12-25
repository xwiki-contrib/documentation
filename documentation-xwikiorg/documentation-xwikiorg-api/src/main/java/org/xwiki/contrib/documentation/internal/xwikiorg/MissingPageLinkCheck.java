/*
 * See the NOTICE file distributed with this work for additional
 * information regarding copyright ownership.
 *
 * This is free software; you can redistribute it and/or modify it
 * under the terms of the GNU Lesser General Public License as
 * published by the Free Software Foundation; either version 2.1 of
 * the License, or (at your option) any later version.
 *
 * This software is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public
 * License along with this software; if not, write to the Free
 * Software Foundation, Inc., 51 Franklin St, Fifth Floor, Boston, MA
 * 02110-1301 USA, or see the FSF site: http://www.fsf.org.
 */
package org.xwiki.contrib.documentation.internal.xwikiorg;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.xwiki.component.annotation.Component;
import org.xwiki.contrib.documentation.DocumentationViolation;
import org.xwiki.contrib.documentation.DocumentationViolationSeverity;
import org.xwiki.contrib.documentation.internal.DocumentationPages;
import org.xwiki.model.EntityType;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.model.reference.DocumentReferenceResolver;
import org.xwiki.model.reference.EntityReference;
import org.xwiki.model.reference.EntityReferenceResolver;
import org.xwiki.rendering.block.Block;
import org.xwiki.rendering.block.LinkBlock;
import org.xwiki.rendering.block.XDOM;
import org.xwiki.rendering.block.match.ClassBlockMatcher;
import org.xwiki.rendering.listener.reference.ResourceReference;

import com.xpn.xwiki.XWikiContext;
import com.xpn.xwiki.XWikiException;
import com.xpn.xwiki.doc.XWikiDocument;
import com.xpn.xwiki.objects.BaseObject;
import com.xpn.xwiki.objects.classes.PageClass;
import com.xpn.xwiki.objects.classes.TextAreaClass;

/**
 * Verify that a documentation page doesn't link to pages that don't exist. The links of the content are checked, and so
 * are the ones of the xobjects of the application: the links of their wiki content properties (such as the FAQ), and
 * the pages selected in their page properties. Deleting or moving a page can break the links of other pages, whose
 * violations are only updated when they're checked again (when they're saved, or by the job checking all pages).
 *
 * @version $Id$
 * @since 1.25
 */
@Component
@Singleton
@Named("missingPageLink")
public class MissingPageLinkCheck extends AbstractXDOMDocumentationCheck
{
    private static final String CHECK_NAME = "Missing Page Link";

    @Inject
    private EntityReferenceResolver<ResourceReference> resourceReferenceResolver;

    @Inject
    @Named("explicit")
    private DocumentReferenceResolver<String> documentReferenceResolver;

    @Inject
    private Provider<XWikiContext> xcontextProvider;

    @Override
    public List<DocumentationViolation> check(XWikiDocument document)
    {
        // Report a missing page once, even when the page links to it several times.
        Set<String> missingPages = new LinkedHashSet<>();
        checkLinks(document.getXDOM(), document, missingPages);
        document.getXObjects().values().stream().flatMap(Collection::stream).filter(Objects::nonNull)
            .filter(object -> isApplicationClass(object.getXClassReference()))
            .forEach(object -> checkObject(object, document, missingPages));
        return missingPages.stream().map(reference -> new DocumentationViolation(
            "Documentation pages must not link to a page that doesn't exist: fix the link, or remove it.",
            String.format("Link reference: [%s]", reference),
            DocumentationViolationSeverity.WARNING)).toList();
    }

    private boolean isApplicationClass(DocumentReference classReference)
    {
        return DocumentationPages.APPLICATION_SPACE.equals(
            classReference.extractFirstReference(EntityType.SPACE).getName());
    }

    private void checkObject(BaseObject object, XWikiDocument document, Set<String> missingPages)
    {
        for (Object property : object.getXClass(this.xcontextProvider.get()).getFieldList()) {
            if (property instanceof TextAreaClass textArea && textArea.isWikiContent()) {
                XDOM xdom = parse(object.getLargeStringValue(textArea.getName()), document.getXDOM(), document,
                    textArea.getName(), CHECK_NAME);
                if (xdom != null) {
                    checkLinks(xdom, document, missingPages);
                }
            } else if (property instanceof PageClass page) {
                getSelectedPages(object, page).forEach(reference -> checkPage(reference,
                    this.documentReferenceResolver.resolve(reference, document.getDocumentReference()),
                    missingPages));
            }
        }
    }

    private List<String> getSelectedPages(BaseObject object, PageClass property)
    {
        List<?> references = property.isMultiSelect() ? object.getListValue(property.getName())
            : List.of(object.getStringValue(property.getName()));
        return references.stream().map(Object::toString).filter(StringUtils::isNotBlank).toList();
    }

    private void checkLinks(XDOM xdom, XWikiDocument document, Set<String> missingPages)
    {
        checkDirectLinks(xdom, document, missingPages);
        checkInsideWikiMacros(xdom, document, null, CHECK_NAME,
            macroXDOM -> checkDirectLinks(macroXDOM, document, missingPages));
    }

    private void checkDirectLinks(XDOM xdom, XWikiDocument document, Set<String> missingPages)
    {
        List<LinkBlock> links = xdom.getBlocks(new ClassBlockMatcher(LinkBlock.class), Block.Axes.DESCENDANT);
        for (LinkBlock link : links) {
            ResourceReference reference = link.getReference();
            // The reference is empty when the link targets an anchor of the current page.
            if (RelatedChildPageCheck.PAGE_RESOURCE_TYPES.contains(reference.getType())
                && !reference.getReference().isEmpty())
            {
                checkPage(reference.getReference(), this.resourceReferenceResolver.resolve(reference,
                    EntityType.DOCUMENT, document.getDocumentReference()), missingPages);
            }
        }
    }

    private void checkPage(String reference, EntityReference page, Set<String> missingPages)
    {
        try {
            XWikiContext xcontext = this.xcontextProvider.get();
            if (page != null && !xcontext.getWiki().exists(new DocumentReference(page), xcontext)) {
                missingPages.add(reference);
            }
        } catch (XWikiException e) {
            this.logger.warn("Failed to check if the page [{}] exists. Ignoring {} check for it. "
                + ROOT_ERROR_CAUSE, page, CHECK_NAME, ExceptionUtils.getRootCauseMessage(e));
        }
    }
}
