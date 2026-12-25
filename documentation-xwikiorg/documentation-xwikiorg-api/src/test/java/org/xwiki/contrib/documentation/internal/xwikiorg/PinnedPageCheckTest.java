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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.xwiki.contrib.documentation.DocumentationViolation;
import org.xwiki.contrib.documentation.DocumentationViolationSeverity;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.test.LogLevel;
import org.xwiki.test.junit5.LogCaptureExtension;
import org.xwiki.test.junit5.mockito.InjectMockComponents;

import com.xpn.xwiki.XWikiException;
import com.xpn.xwiki.doc.XWikiDocument;
import com.xpn.xwiki.objects.classes.BaseClass;
import com.xpn.xwiki.test.MockitoOldcore;
import com.xpn.xwiki.test.junit5.mockito.InjectMockitoOldcore;
import com.xpn.xwiki.test.junit5.mockito.OldcoreTest;
import com.xpn.xwiki.test.reference.ReferenceComponentList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;

/**
 * Unit tests for {@link PinnedPageCheck}.
 *
 * @version $Id$
 */
@OldcoreTest
@ReferenceComponentList
class PinnedPageCheckTest
{
    private static final String WEB_HOME = "WebHome";

    private static final String PROPERTY = "pinnedChildPages";

    private static final List<String> PARENT = List.of("documentation", "xs", "user", "like");

    private static final DocumentReference NESTED_PAGE =
        new DocumentReference("xwiki", List.of("documentation", "xs", "user", "like", "nested"), WEB_HOME);

    private static final DocumentReference TERMINAL_PAGE = new DocumentReference("xwiki", PARENT, "terminal");

    @InjectMockComponents
    private PinnedPageCheck check;

    @InjectMockitoOldcore
    private MockitoOldcore oldcore;

    @RegisterExtension
    private LogCaptureExtension logCapture = new LogCaptureExtension(LogLevel.WARN);

    @Test
    void checkWhenOnlyOtherPagesArePinned() throws Exception
    {
        // "terminal/" and "nested" are the names of a nested page and of a terminal page, i.e. of other pages.
        pin(PARENT, "other/", "terminal/", "nested");

        List<DocumentationViolation> violations = check(NESTED_PAGE);
        assertEquals(1, violations.size());
        assertEquals("Documentation pages must be pinned in the navigation panel when other pages of the same level "
            + "are: otherwise they're displayed below the pinned pages, in alphabetical order. Pin this page in the "
            + "\"Pinned Child Pages\" tab of the Children of its parent page, then save it again to update "
            + "this warning.",
            violations.get(0).getViolationMessage());
        assertEquals("Navigation panel: page not pinned", violations.get(0).getViolationContext());
        assertEquals(DocumentationViolationSeverity.WARNING, violations.get(0).getViolationSeverity());
        assertEquals(1, check(TERMINAL_PAGE).size());
    }

    @Test
    void checkWhenPagesArePinned() throws Exception
    {
        pin(PARENT, "other/", "nested/", "terminal", "a%2Fb%25+c/");

        assertEquals(0, check(NESTED_PAGE).size());
        assertEquals(0, check(TERMINAL_PAGE).size());
        assertEquals(0, check(new DocumentReference("xwiki",
            List.of("documentation", "xs", "user", "like", "a/b% c"), WEB_HOME)).size());
    }

    @Test
    void checkWhenNoPageIsPinned() throws Exception
    {
        // The space has no WebPreferences page.
        assertEquals(0, check(NESTED_PAGE).size());

        // All the pages were unpinned.
        pin(PARENT);
        assertEquals(0, check(NESTED_PAGE).size());
    }

    @Test
    void checkWhenPageIsHiddenOrOutsideOfTheDocumentationTree() throws Exception
    {
        pin(PARENT, "other/");
        XWikiDocument hiddenPage = new XWikiDocument(NESTED_PAGE);
        hiddenPage.setHidden(true);
        assertEquals(0, this.check.check(hiddenPage).size());

        pin(List.of("Main"), "other/");
        assertEquals(0, check(new DocumentReference("xwiki", List.of("Main", "nested"), WEB_HOME)).size());
        // A page without parent page.
        assertEquals(0, check(new DocumentReference("xwiki", "Main", WEB_HOME)).size());
    }

    @Test
    void checkWhenTopLevelPage() throws Exception
    {
        pin(List.of("documentation", "xs", "user"), "get-started/");
        assertEquals(1,
            check(new DocumentReference("xwiki", List.of("documentation", "xs", "user", "like"), WEB_HOME)).size());

        // The extensions are listed in alphabetical order.
        pin(List.of("documentation", "extensions", "user"), "get-started/");
        assertEquals(0, check(
            new DocumentReference("xwiki", List.of("documentation", "extensions", "user", "jira"), WEB_HOME)).size());

        // The pages of an extension are checked.
        pin(List.of("documentation", "extensions", "user", "jira"), "other/");
        assertEquals(1, check(new DocumentReference("xwiki",
            List.of("documentation", "extensions", "user", "jira", "count-issues"), WEB_HOME)).size());
    }

    @Test
    void checkWhenPinnedPagesCannotBeLoaded() throws Exception
    {
        doThrow(new XWikiException(0, 0, "load failed")).when(this.oldcore.getSpyXWiki())
            .getDocument(eq(new DocumentReference("xwiki", PARENT, "WebPreferences")), any());

        assertEquals(0, check(TERMINAL_PAGE).size());
        assertEquals("Failed to get the pinned pages of the level of [xwiki:documentation.xs.user.like.terminal]. "
            + "Ignoring the pinned page check. Root error cause: [XWikiException: Error number 0 in 0: load failed]",
            this.logCapture.getMessage(0));
    }

    private List<DocumentationViolation> check(DocumentReference reference)
    {
        return this.check.check(new XWikiDocument(reference));
    }

    /**
     * Pins pages the way XWiki does it.
     *
     * @param space the space of the parent page
     * @param pinnedNames the stored names of the pinned pages
     */
    private void pin(List<String> space, String... pinnedNames) throws Exception
    {
        XWikiDocument classDocument = this.oldcore.getSpyXWiki().getDocument(
            new DocumentReference("xwiki", "XWiki", "PinnedChildPagesClass"), this.oldcore.getXWikiContext());
        BaseClass xclass = classDocument.getXClass();
        if (xclass.get(PROPERTY) == null) {
            xclass.addStaticListField(PROPERTY).setMultiSelect(true);
            this.oldcore.getSpyXWiki().saveDocument(classDocument, this.oldcore.getXWikiContext());
        }
        XWikiDocument storage = this.oldcore.getSpyXWiki().getDocument(
            new DocumentReference("xwiki", space, "WebPreferences"), this.oldcore.getXWikiContext());
        storage.getXObject(classDocument.getDocumentReference(), true, this.oldcore.getXWikiContext())
            .setStringListValue(PROPERTY, List.of(pinnedNames));
        this.oldcore.getSpyXWiki().saveDocument(storage, this.oldcore.getXWikiContext());
    }
}
