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

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.xwiki.contrib.documentation.DocumentationViolation;
import org.xwiki.contrib.documentation.DocumentationViolationSeverity;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.test.junit5.mockito.ComponentTest;
import org.xwiki.test.junit5.mockito.InjectMockComponents;

import com.xpn.xwiki.doc.XWikiDocument;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link DepthCheck}.
 *
 * @version $Id$
 */
@ComponentTest
class DepthCheckTest
{
    private static final String WEB_HOME = "WebHome";

    @InjectMockComponents
    private DepthCheck check;

    private List<DocumentationViolation> check(String name, String... spaces)
    {
        XWikiDocument document = mock(XWikiDocument.class);
        when(document.getDocumentReference()).thenReturn(new DocumentReference("xwiki", Arrays.asList(spaces), name));
        return this.check.check(document);
    }

    private void assertTooDeep(int expectedLevel, List<DocumentationViolation> violations)
    {
        assertEquals(1, violations.size());
        assertEquals("Documentation pages should be at most 6 levels below the User, Administrator or Developer "
            + "Documentation page, since deeper pages are hard to find. Check that the levels above the page are not "
            + "artificial, i.e. that they group pages by subject rather than by kind of page.",
            violations.get(0).getViolationMessage());
        assertEquals("Level: [" + expectedLevel + "]", violations.get(0).getViolationContext());
        assertEquals(DocumentationViolationSeverity.WARNING, violations.get(0).getViolationSeverity());
    }

    @Test
    void checkWhenNestedPageIsAtMaximumLevel()
    {
        assertEquals(0, check(WEB_HOME, "documentation", "xs", "user", "l1", "l2", "l3", "l4", "l5", "l6").size());
    }

    @Test
    void checkWhenNestedPageIsTooDeep()
    {
        assertTooDeep(7, check(WEB_HOME, "documentation", "xs", "admin", "l1", "l2", "l3", "l4", "l5", "l6", "l7"));
    }

    @Test
    void checkWhenTerminalPageIsAtMaximumLevel()
    {
        assertEquals(0, check("l6", "documentation", "extensions", "dev", "l1", "l2", "l3", "l4", "l5").size());
    }

    @Test
    void checkWhenTerminalPageIsTooDeep()
    {
        // A terminal page is one level below the nested page of its space.
        assertTooDeep(7, check("l7", "documentation", "extensions", "dev", "l1", "l2", "l3", "l4", "l5", "l6"));
    }

    @Test
    void checkWhenTerminalPageIsTooDeepUnderBundledExtensions()
    {
        assertTooDeep(7, check("l7", "documentation", "xs", "user", "l1", "l2", "l3", "l4", "l5", "l6"));
    }

    @Test
    void checkWhenPageIsAtFirstLevelOrIsTheAudiencePage()
    {
        assertEquals(0, check(WEB_HOME, "documentation", "xs", "user").size());
        assertEquals(0, check("terminal", "documentation", "xs", "user").size());
        assertEquals(0, check(WEB_HOME, "documentation", "xs", "user", "l1").size());
    }

    @Test
    void checkWhenPageIsNotUnderAnAudiencePage()
    {
        List<String> deepSpaces = List.of("l1", "l2", "l3", "l4", "l5", "l6", "l7");
        assertEquals(0, check(WEB_HOME, withDeepSpaces(deepSpaces, "documentation", "xs", "users")).size());
        assertEquals(0, check(WEB_HOME, withDeepSpaces(deepSpaces, "documentation", "contrib", "user")).size());
        assertEquals(0, check(WEB_HOME, withDeepSpaces(deepSpaces, "Documentation", "xs", "user")).size());
        assertEquals(0, check(WEB_HOME, "documentation", "xs").size());
        assertEquals(0, check("page", "Main").size());
    }

    private String[] withDeepSpaces(List<String> deepSpaces, String... rootSpaces)
    {
        return Stream.concat(Stream.of(rootSpaces), deepSpaces.stream()).toArray(String[]::new);
    }
}
