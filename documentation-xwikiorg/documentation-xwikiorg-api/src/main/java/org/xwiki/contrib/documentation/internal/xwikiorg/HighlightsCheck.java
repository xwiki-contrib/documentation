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

import java.util.ArrayList;
import java.util.List;

import javax.inject.Inject;
import javax.inject.Named;
import javax.inject.Singleton;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.xwiki.component.annotation.Component;
import org.xwiki.contrib.documentation.DocumentationViolation;
import org.xwiki.contrib.documentation.DocumentationViolationSeverity;
import org.xwiki.contrib.documentation.internal.DocumentationSummaries;
import org.xwiki.model.EntityType;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.model.reference.EntityReference;
import org.xwiki.model.reference.EntityReferenceResolver;
import org.xwiki.model.reference.EntityReferenceSerializer;
import org.xwiki.query.Query;
import org.xwiki.query.QueryException;
import org.xwiki.query.QueryManager;
import org.xwiki.rendering.block.Block;
import org.xwiki.rendering.block.LinkBlock;
import org.xwiki.rendering.block.ListBLock;
import org.xwiki.rendering.block.ListItemBlock;
import org.xwiki.rendering.block.XDOM;
import org.xwiki.rendering.block.match.ClassBlockMatcher;
import org.xwiki.rendering.listener.reference.ResourceReference;
import org.xwiki.rendering.renderer.BlockRenderer;
import org.xwiki.rendering.renderer.printer.DefaultWikiPrinter;
import org.xwiki.rendering.renderer.printer.WikiPrinter;

import com.xpn.xwiki.doc.XWikiDocument;
import com.xpn.xwiki.objects.BaseObject;

/**
 * Verify the Highlights field of documentation pages: it should be filled once the page has more than 15 descendant
 * documentation pages (the pages located under it at any depth, which its "More" section lists), it must not have
 * more than 6 highlights, and each highlight must be a first-level list item holding a link to the highlighted page.
 * As when the highlight is displayed, the highlighted page is the one targeted by its first link that targets a page:
 * a URL or a section of the current page isn't a page to highlight. A highlight is described by the summary of the
 * highlighted page, so it should have no nested list item when that page has a summary (the nested item wouldn't be
 * displayed), and one nested list item holding its one-line description otherwise, until the highlighted page gets a
 * summary. The summaries are read whatever the rights of the
 * user saving the page, and these violations are only updated when the page is checked again (for example when it's
 * saved), not when a highlighted page gets or loses its summary, or when a page is added or removed under it.
 *
 * @version $Id$
 * @since 1.15
 */
@Component
@Singleton
@Named("highlights")
public class HighlightsCheck extends AbstractXDOMDocumentationCheck
{
    private static final int MAX_HIGHLIGHTS = 6;

    /**
     * Highlights are recommended once a page has more descendant pages than this, which is the number of pages
     * displayed by default by the Live Data of the "More" section listing them: past it, readers have to filter or go
     * to the next Live Data page to see the other pages.
     */
    private static final int HIGHLIGHTS_THRESHOLD = 15;

    private static final String HIGHLIGHTS_PROPERTY = "highlights";

    private static final String CHECK_NAME = "Highlights";

    private static final String CONTEXT_FORMAT = "Highlight : %s";

    private static final String DEFAULT_DOCUMENT_NAME = "WebHome";

    /**
     * Count the descendant pages that are documentation pages, i.e. the pages listed by the "More" section: the
     * terminal pages of the page's own space and all the pages of the spaces located under it, at any depth. Only
     * documentation pages count, so that technical pages don't push a page over the threshold.
     */
    private static final String DESCENDANT_PAGE_COUNT_QUERY = "select count(distinct doc.fullName) "
        + "from XWikiDocument doc, BaseObject obj "
        + "where obj.name = doc.fullName and obj.className = 'DocApp.Code.DocumentationClass' "
        + "and doc.translation = 0 "
        + "and ((doc.space = :space and doc.name <> 'WebHome') or doc.space like :descendantSpaces)";

    @Inject
    @Named("plain/1.0")
    private BlockRenderer plainTextRenderer;

    @Inject
    private QueryManager queryManager;

    @Inject
    private DocumentationSummaries summaries;

    @Inject
    private EntityReferenceResolver<ResourceReference> resourceReferenceResolver;

    @Inject
    @Named("local")
    private EntityReferenceSerializer<String> localSerializer;

    @Override
    public List<DocumentationViolation> check(XWikiDocument document)
    {
        List<DocumentationViolation> violations = new ArrayList<>();

        BaseObject docObject = document.getXObject(DOCUMENTATION_CLASS_REFERENCE);
        if (docObject != null && StringUtils.isBlank(docObject.getLargeStringValue(HIGHLIGHTS_PROPERTY))) {
            checkDescendantPageCount(document.getDocumentReference(), violations);
        }

        XDOM highlightsXDOM =
            parseXPropertyXDOM(document, document.getXDOM(), HIGHLIGHTS_PROPERTY, CHECK_NAME, CHECK_NAME);
        if (highlightsXDOM != null) {
            List<ListItemBlock> highlights = getFirstLevelItems(highlightsXDOM);
            if (highlights.size() > MAX_HIGHLIGHTS) {
                violations.add(new DocumentationViolation(String.format(
                    "There are %s highlights in this page, while a maximum of %s is allowed.", highlights.size(),
                    MAX_HIGHLIGHTS), "", DocumentationViolationSeverity.ERROR));
            }
            for (ListItemBlock highlight : highlights) {
                checkHighlight(highlight, document.getDocumentReference(), violations);
            }
        }

        return violations;
    }

    private void checkDescendantPageCount(DocumentReference documentReference,
        List<DocumentationViolation> violations)
    {
        // A terminal page cannot have descendant pages.
        if (!DEFAULT_DOCUMENT_NAME.equals(documentReference.getName())) {
            return;
        }

        try {
            String space = this.localSerializer.serialize(documentReference.getLastSpaceReference());
            List<Long> result = this.queryManager.<Long>createQuery(DESCENDANT_PAGE_COUNT_QUERY, Query.HQL)
                .bindValue("space", space)
                .bindValue("descendantSpaces").literal(space + '.').anyChars().query()
                .setWiki(documentReference.getWikiReference().getName())
                .execute();
            if (result.get(0) > HIGHLIGHTS_THRESHOLD) {
                // The number of descendant pages isn't part of the context, so that a false positive mark survives
                // pages being added or removed under the page (the mark is kept as long as the context is the same).
                violations.add(new DocumentationViolation(String.format(
                    "Highlights are recommended for pages with more than %s descendant pages, to guide readers to "
                        + "the most important ones.", HIGHLIGHTS_THRESHOLD),
                    String.format("Descendant pages: more than %s", HIGHLIGHTS_THRESHOLD),
                    DocumentationViolationSeverity.WARNING));
            }
        } catch (QueryException e) {
            this.logger.warn("Failed to count the descendant pages of [{}]. Ignoring the Highlights recommendation. "
                + ROOT_ERROR_CAUSE, documentReference, ExceptionUtils.getRootCauseMessage(e));
        }
    }

    private List<ListItemBlock> getFirstLevelItems(XDOM xdom)
    {
        List<ListItemBlock> items = new ArrayList<>();
        List<ListBLock> lists = xdom.getBlocks(new ClassBlockMatcher(ListBLock.class), Block.Axes.DESCENDANT);
        for (ListBLock list : lists) {
            // Only consider lists that are not nested inside another list item.
            if (list.getFirstBlock(new ClassBlockMatcher(ListItemBlock.class), Block.Axes.ANCESTOR) == null) {
                for (Block child : list.getChildren()) {
                    if (child instanceof ListItemBlock listItemBlock) {
                        items.add(listItemBlock);
                    }
                }
            }
        }
        return items;
    }

    private void checkHighlight(ListItemBlock highlight, DocumentReference documentReference,
        List<DocumentationViolation> violations)
    {
        List<Block> ownContent = new ArrayList<>();
        int nestedItemCount = 0;
        for (Block child : highlight.getChildren()) {
            if (child instanceof ListBLock) {
                nestedItemCount += child.getBlocks(new ClassBlockMatcher(ListItemBlock.class), Block.Axes.CHILD)
                    .size();
            } else {
                ownContent.add(child);
            }
        }

        String context = String.format(CONTEXT_FORMAT, getText(ownContent));
        LinkBlock link = getPageLink(ownContent);
        if (link == null) {
            violations.add(new DocumentationViolation(
                "A highlight must hold a link to the highlighted page.", context,
                DocumentationViolationSeverity.WARNING));
        }
        if (nestedItemCount > 1) {
            violations.add(new DocumentationViolation(
                "A highlight must have at most one nested list item, holding a one-line description of the "
                    + "highlighted page.", context, DocumentationViolationSeverity.WARNING));
        } else if (link != null) {
            checkDescription(nestedItemCount == 1, hasSummary(link, documentReference), context, violations);
        }
    }

    private void checkDescription(boolean hasDescription, boolean hasSummary, String context,
        List<DocumentationViolation> violations)
    {
        if (hasSummary && hasDescription) {
            violations.add(new DocumentationViolation(
                "The nested list item of a highlight isn't displayed since the highlighted page has a summary, "
                    + "which describes the highlight: remove it.", context, DocumentationViolationSeverity.WARNING));
        } else if (!hasSummary && !hasDescription) {
            violations.add(new DocumentationViolation(
                "The highlighted page has no summary to describe the highlight: add a summary to that page, or "
                    + "until then, a nested list item holding a one-line description of it.", context,
                DocumentationViolationSeverity.WARNING));
        }
    }

    /**
     * @return the link to the highlighted page, found the same way as when the highlight is displayed: the first link
     *     of a block of the highlight that targets a page, an empty reference (such as a link to an anchor of the
     *     current page) not targeting one; {@code null} when there's none, for example when the highlight only links
     *     to a URL
     */
    private LinkBlock getPageLink(List<Block> blocks)
    {
        ClassBlockMatcher linkMatcher = new ClassBlockMatcher(LinkBlock.class);
        for (Block block : blocks) {
            LinkBlock link = (LinkBlock) block.getFirstBlock(linkMatcher, Block.Axes.DESCENDANT_OR_SELF);
            if (link != null && RelatedChildPageCheck.PAGE_RESOURCE_TYPES.contains(link.getReference().getType())
                && !link.getReference().getReference().isEmpty())
            {
                return link;
            }
        }
        return null;
    }

    private boolean hasSummary(LinkBlock link, DocumentReference documentReference)
    {
        EntityReference linkedReference =
            this.resourceReferenceResolver.resolve(link.getReference(), EntityType.DOCUMENT, documentReference);
        return linkedReference != null
            && !this.summaries.getSummaryWithoutRightCheck(new DocumentReference(linkedReference)).isEmpty();
    }

    private String getText(List<Block> blocks)
    {
        WikiPrinter printer = new DefaultWikiPrinter();
        this.plainTextRenderer.render(blocks, printer);
        return printer.toString().trim();
    }
}
