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

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;

import org.apache.commons.lang3.exception.ExceptionUtils;
import org.slf4j.Logger;
import org.xwiki.component.annotation.Component;
import org.xwiki.contrib.documentation.DocumentationCheck;
import org.xwiki.contrib.documentation.DocumentationViolation;
import org.xwiki.contrib.documentation.DocumentationViolationSeverity;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.model.reference.LocalDocumentReference;
import org.xwiki.model.reference.SpaceReference;

import com.xpn.xwiki.XWikiContext;
import com.xpn.xwiki.XWikiException;
import com.xpn.xwiki.doc.XWikiDocument;
import com.xpn.xwiki.objects.BaseObject;

/**
 * Verify that a documentation page is pinned in the navigation panel when other pages of the same level are: the pages
 * that aren't pinned are displayed below the pinned ones, in alphabetical order, which looks unintentional. Nothing is
 * reported when no page of the level is pinned, nor for hidden pages, which the navigation panel doesn't display. The
 * top-level pages of the extensions ({@code documentation.extensions.<user|admin|dev>.<page>}) are exempt, since the
 * extensions are listed in alphabetical order. The violation is only updated when the page is checked again (for
 * example when it's saved), not when it's pinned or unpinned.
 *
 * @version $Id$
 * @since 1.25
 */
@Component
@Singleton
@Named("pinnedPage")
public class PinnedPageCheck implements DocumentationCheck
{
    private static final LocalDocumentReference PINNED_PAGES_CLASS_REFERENCE =
        new LocalDocumentReference("XWiki", "PinnedChildPagesClass");

    private static final String WEB_HOME = "WebHome";

    /**
     * Ends the name of the pinned pages that are nested pages, as opposed to terminal pages.
     */
    private static final String NESTED_PAGE_MARKER = "/";

    @Inject
    private Provider<XWikiContext> xcontextProvider;

    @Inject
    private Logger logger;

    @Override
    public List<DocumentationViolation> check(XWikiDocument document)
    {
        DocumentReference reference = document.getDocumentReference();
        if (!isCheckedPage(reference) || document.isHidden()) {
            return List.of();
        }

        try {
            List<DocumentReference> pinnedPages = getPinnedPages(reference);
            if (!pinnedPages.isEmpty() && !pinnedPages.contains(reference)) {
                return List.of(new DocumentationViolation(
                    "Documentation pages must be pinned in the navigation panel when other pages of the same level "
                        + "are: otherwise they're displayed below the pinned pages, in alphabetical order. Pin this "
                        + "page in the \"Pinned Child Pages\" tab of the Children of its parent page, then save it "
                        + "again to update this warning.",
                    "Navigation panel: page not pinned",
                    DocumentationViolationSeverity.WARNING));
            }
        } catch (XWikiException e) {
            this.logger.warn("Failed to get the pinned pages of the level of [{}]. Ignoring the pinned page check. "
                + "Root error cause: [{}]", reference, ExceptionUtils.getRootCauseMessage(e));
        }
        return List.of();
    }

    private boolean isCheckedPage(DocumentReference reference)
    {
        int level = TopLevelPageCheck.getLevel(reference);
        return level > 1 || (level == 1 && !"extensions".equals(reference.getSpaceReferences().get(1).getName()));
    }

    /**
     * @return the references of the pages pinned at the level of the passed page, which are stored in the
     *     {@code WebPreferences} page of the space of the parent page
     */
    private List<DocumentReference> getPinnedPages(DocumentReference reference) throws XWikiException
    {
        SpaceReference space = reference.getLastSpaceReference();
        SpaceReference parentSpace =
            WEB_HOME.equals(reference.getName()) ? new SpaceReference(space.getParent()) : space;
        XWikiContext xcontext = this.xcontextProvider.get();
        BaseObject object = xcontext.getWiki()
            .getDocument(new DocumentReference("WebPreferences", parentSpace), xcontext)
            .getXObject(PINNED_PAGES_CLASS_REFERENCE);
        if (object == null) {
            return List.of();
        }
        List<?> names = object.getListValue("pinnedChildPages");
        return names.stream().map(name -> resolve(name.toString(), parentSpace)).toList();
    }

    private DocumentReference resolve(String pinnedName, SpaceReference parentSpace)
    {
        boolean isNested = pinnedName.endsWith(NESTED_PAGE_MARKER);
        // XWiki encodes the special characters of the name, such as the slash.
        String name = URLDecoder.decode(
            isNested ? pinnedName.substring(0, pinnedName.length() - 1) : pinnedName, StandardCharsets.UTF_8);
        return isNested ? new DocumentReference(WEB_HOME, new SpaceReference(name, parentSpace))
            : new DocumentReference(name, parentSpace);
    }
}
