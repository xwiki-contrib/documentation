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

import java.util.List;

import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.inject.Singleton;

import org.apache.commons.lang3.exception.ExceptionUtils;
import org.slf4j.Logger;
import org.xwiki.component.annotation.Component;
import org.xwiki.contrib.documentation.DocumentationCheck;
import org.xwiki.contrib.documentation.DocumentationViolation;
import org.xwiki.contrib.documentation.DocumentationViolationSeverity;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.model.reference.EntityReference;
import org.xwiki.model.reference.EntityReferenceSerializer;
import org.xwiki.query.Query;
import org.xwiki.query.QueryException;
import org.xwiki.query.QueryManager;

import com.xpn.xwiki.doc.XWikiDocument;

/**
 * Verify that a documentation page doesn't have too many direct child pages: past 20, readers stop reading the
 * navigation tree and start guessing. The audience pages ({@code documentation.<xs|extensions>.<user|admin|dev>}) are
 * exempt since they list every topic, and there's no limit on how many topics a wiki documents. Only the pages
 * displayed in the navigation tree count, i.e. not the hidden ones nor {@code WebPreferences}, whether they're
 * documentation pages or not (unlike the threshold of {@link HighlightsCheck}, which is about the documentation pages
 * listed by the "More" section). A page whose
 * children are one flat list with nothing meaningful to group them by may go over the limit: its violation is then
 * marked as a false positive, which is why the violation context doesn't hold the number of child pages (a false
 * positive mark is kept as long as the violation keeps the same context). The violation is only updated when the page
 * is checked again (for example when it's saved), not when a child page is added or removed.
 *
 * @version $Id$
 * @since 1.22
 */
@Component
@Singleton
@Named("childPages")
public class ChildPagesCheck implements DocumentationCheck
{
    private static final int MAX_CHILD_PAGES = 20;

    /**
     * The number of spaces of the top-level pages, i.e. {@code documentation.<xs|extensions>.<user|admin|dev>.<page>};
     * the pages located higher, such as the audience pages, aren't checked.
     */
    private static final int TOP_LEVEL_SPACE_COUNT = 4;

    /**
     * Count the terminal pages of the page's own space displayed in the navigation tree, i.e. excluding the hidden
     * pages, the translations and the {@code WebPreferences} page (even when it's not hidden).
     */
    private static final String TERMINAL_CHILD_PAGE_COUNT_QUERY = "select count(doc.fullName) from XWikiDocument doc "
        + "where doc.space = :space and doc.name not in ('WebHome', 'WebPreferences') and doc.translation = 0 "
        + "and (doc.hidden <> true or doc.hidden is null)";

    /**
     * Count the direct child spaces displayed in the navigation tree, i.e. the spaces holding at least one page that is
     * not hidden, whether their home page exists or not.
     */
    private static final String NESTED_CHILD_PAGE_COUNT_QUERY = "select count(space.reference) from XWikiSpace space "
        + "where space.parent = :space and space.hidden = false";

    @Inject
    private QueryManager queryManager;

    @Inject
    @Named("local")
    private EntityReferenceSerializer<String> localSerializer;

    @Inject
    private Logger logger;

    @Override
    public List<DocumentationViolation> check(XWikiDocument document)
    {
        DocumentReference reference = document.getDocumentReference();
        if (!isCheckedPage(reference)) {
            return List.of();
        }

        try {
            String space = this.localSerializer.serialize(reference.getLastSpaceReference());
            String wiki = reference.getWikiReference().getName();
            long childPageCount =
                count(TERMINAL_CHILD_PAGE_COUNT_QUERY, space, wiki) + count(NESTED_CHILD_PAGE_COUNT_QUERY, space, wiki);
            if (childPageCount > MAX_CHILD_PAGES) {
                return List.of(new DocumentationViolation(String.format(
                    "Documentation pages should have at most %s direct child pages: group them into subtopics that "
                        + "mean something to the reader. When the child pages are one flat list with nothing "
                        + "meaningful to group them by, mark this violation as a false positive.", MAX_CHILD_PAGES),
                    String.format("Direct child pages: more than %s", MAX_CHILD_PAGES),
                    DocumentationViolationSeverity.WARNING));
            }
        } catch (QueryException e) {
            this.logger.warn("Failed to count the direct child pages of [{}]. Ignoring the maximum number of child "
                + "pages check. Root error cause: [{}]", reference, ExceptionUtils.getRootCauseMessage(e));
        }
        return List.of();
    }

    private long count(String statement, String space, String wiki) throws QueryException
    {
        List<Long> result = this.queryManager.<Long>createQuery(statement, Query.HQL)
            .bindValue("space", space)
            .setWiki(wiki)
            .execute();
        return result.get(0);
    }

    /**
     * @param reference the reference of a page
     * @return {@code true} if the page is a nested page located under an audience page, i.e. the only pages that can
     *     have child pages and that aren't exempt
     */
    private boolean isCheckedPage(DocumentReference reference)
    {
        List<String> spaces = reference.getSpaceReferences().stream().map(EntityReference::getName).toList();
        return "WebHome".equals(reference.getName()) && spaces.size() >= TOP_LEVEL_SPACE_COUNT
            && isUnderAudiencePage(spaces);
    }

    private boolean isUnderAudiencePage(List<String> spaces)
    {
        return "documentation".equals(spaces.get(0)) && List.of("xs", "extensions").contains(spaces.get(1))
            && TopLevelPageCheck.AUDIENCES.contains(spaces.get(2));
    }
}
