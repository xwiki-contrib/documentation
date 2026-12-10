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
package org.xwiki.contrib.documentation.internal;

import java.util.ArrayList;
import java.util.List;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import org.xwiki.component.annotation.Component;
import org.xwiki.model.EntityType;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.model.reference.EntityReference;
import org.xwiki.model.reference.EntityReferenceResolver;
import org.xwiki.rendering.block.Block;
import org.xwiki.rendering.block.LinkBlock;
import org.xwiki.rendering.block.ListBLock;
import org.xwiki.rendering.block.ListItemBlock;
import org.xwiki.rendering.block.XDOM;
import org.xwiki.rendering.block.match.ClassBlockMatcher;
import org.xwiki.rendering.listener.reference.ResourceReference;
import org.xwiki.rendering.listener.reference.ResourceType;

/**
 * Reads the highlights of parsed Highlights (the {@code highlights} property of a
 * {@code DocApp.Code.DocumentationClass} or {@code DocApp.Code.LandingPageClass} object), so that displaying them and
 * checking them agree on what a highlight and its highlighted page are.
 * <ul>
 * <li>A highlight is a first-level list item. The nested list items are its descriptions, not highlights.</li>
 * <li>The highlighted page is the one targeted by the first link to a page found in the highlight's own content. Only
 * the first link of each block of the own content is considered: a page link that follows another link in the same
 * block (for example both in one bold text) isn't found.</li>
 * <li>An external URL or a link to a section of the current page doesn't target a page to highlight.</li>
 * </ul>
 *
 * @version $Id$
 * @since 1.24.1
 */
@Component(roles = DocumentationHighlights.class)
@Singleton
public class DocumentationHighlights
{
    /**
     * The link types that target a page. A link to an attachment of a page, for example, is not a link to the page
     * itself.
     */
    public static final List<ResourceType> PAGE_RESOURCE_TYPES =
        List.of(ResourceType.DOCUMENT, ResourceType.PAGE, ResourceType.SPACE);

    /**
     * A highlight of the Highlights. Its lists are copies taken when the highlight is read: they don't follow later
     * changes of the XDOM.
     *
     * @param item the first-level list item holding the highlight, part of the passed XDOM
     * @param ownContent the children of the list item that aren't nested lists, holding the link to the highlighted
     *     page
     * @param descriptionLists the nested lists of the list item, each of their items being a description of the
     *     highlight
     * @param pageLink the link to the highlighted page, {@code null} when the highlight has no link to a page
     * @param highlightedPage the resolved reference of the highlighted page, {@code null} when the highlight has no
     *     link to a page
     */
    public record Highlight(ListItemBlock item, List<Block> ownContent, List<ListBLock> descriptionLists,
        LinkBlock pageLink, DocumentReference highlightedPage)
    {
        /**
         * @return the number of descriptions of the highlight, i.e. its second-level list items
         */
        public int descriptionCount()
        {
            return this.descriptionLists.stream()
                .mapToInt(list -> list.getBlocks(new ClassBlockMatcher(ListItemBlock.class), Block.Axes.CHILD).size())
                .sum();
        }
    }

    @Inject
    private EntityReferenceResolver<ResourceReference> resourceReferenceResolver;

    /**
     * @param xdom the parsed Highlights; the returned highlights point to its blocks, so that the caller can change
     *     them in place
     * @param documentReference the reference of the document holding the Highlights, against which the relative
     *     references of the highlighted pages are resolved
     * @return the highlights, in their order in the Highlights
     */
    public List<Highlight> getHighlights(XDOM xdom, DocumentReference documentReference)
    {
        List<Highlight> highlights = new ArrayList<>();
        for (ListBLock list : xdom.<ListBLock>getBlocks(new ClassBlockMatcher(ListBLock.class),
            Block.Axes.DESCENDANT))
        {
            // Only the first-level list items are highlights, the nested ones are their descriptions.
            if (list.getFirstBlock(new ClassBlockMatcher(ListItemBlock.class), Block.Axes.ANCESTOR) == null) {
                for (Block child : list.getChildren()) {
                    if (child instanceof ListItemBlock item) {
                        highlights.add(getHighlight(item, documentReference));
                    }
                }
            }
        }
        return highlights;
    }

    private Highlight getHighlight(ListItemBlock item, DocumentReference documentReference)
    {
        List<Block> ownContent = new ArrayList<>();
        List<ListBLock> descriptionLists = new ArrayList<>();
        for (Block child : item.getChildren()) {
            if (child instanceof ListBLock list) {
                descriptionLists.add(list);
            } else {
                ownContent.add(child);
            }
        }
        LinkBlock pageLink = getPageLink(ownContent);
        DocumentReference highlightedPage = null;
        if (pageLink != null) {
            EntityReference linkedReference = this.resourceReferenceResolver.resolve(pageLink.getReference(),
                EntityType.DOCUMENT, documentReference);
            if (linkedReference != null) {
                highlightedPage = new DocumentReference(linkedReference);
            }
        }
        return new Highlight(item, List.copyOf(ownContent), List.copyOf(descriptionLists), pageLink, highlightedPage);
    }

    private LinkBlock getPageLink(List<Block> ownContent)
    {
        ClassBlockMatcher linkMatcher = new ClassBlockMatcher(LinkBlock.class);
        for (Block block : ownContent) {
            LinkBlock link = block.getFirstBlock(linkMatcher, Block.Axes.DESCENDANT_OR_SELF);
            // A link with an empty reference (for example to an anchor of the current page) doesn't target a page.
            if (link != null && PAGE_RESOURCE_TYPES.contains(link.getReference().getType())
                && !link.getReference().getReference().isEmpty())
            {
                return link;
            }
        }
        return null;
    }
}
