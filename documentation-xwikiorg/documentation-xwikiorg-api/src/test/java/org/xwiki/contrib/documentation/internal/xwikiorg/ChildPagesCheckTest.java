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

import jakarta.inject.Named;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.xwiki.contrib.documentation.DocumentationViolation;
import org.xwiki.contrib.documentation.DocumentationViolationSeverity;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.model.reference.EntityReferenceSerializer;
import org.xwiki.query.Query;
import org.xwiki.query.QueryException;
import org.xwiki.query.QueryManager;
import org.xwiki.test.LogLevel;
import org.xwiki.test.junit5.LogCaptureExtension;
import org.xwiki.test.junit5.mockito.ComponentTest;
import org.xwiki.test.junit5.mockito.InjectMockComponents;
import org.xwiki.test.junit5.mockito.MockComponent;

import com.xpn.xwiki.doc.XWikiDocument;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link ChildPagesCheck}.
 *
 * @version $Id$
 */
@ComponentTest
class ChildPagesCheckTest
{
    private static final String WEB_HOME = "WebHome";

    @InjectMockComponents
    private ChildPagesCheck check;

    @MockComponent
    private QueryManager queryManager;

    @MockComponent
    @Named("local")
    private EntityReferenceSerializer<String> localSerializer;

    @RegisterExtension
    private LogCaptureExtension logCapture = new LogCaptureExtension(LogLevel.WARN);

    private Query query;

    @BeforeEach
    void setUp() throws Exception
    {
        this.query = mock(Query.class);
        when(this.queryManager.createQuery(anyString(), eq(Query.HQL))).thenReturn(this.query);
        when(this.query.bindValue(anyString(), any())).thenReturn(this.query);
        when(this.query.setWiki(any())).thenReturn(this.query);
        when(this.localSerializer.serialize(any())).thenReturn("serialized.space");
    }

    @Test
    void checkWhenTooManyChildPages() throws Exception
    {
        List<DocumentationViolation> violations =
            check(9, 12, WEB_HOME, "documentation", "extensions", "admin", "confluence", "translations");

        assertEquals(1, violations.size());
        assertEquals("Documentation pages should have at most 20 direct child pages: group them into subtopics that "
            + "mean something to the reader. When the child pages are one flat list with nothing meaningful to group "
            + "them by, mark this violation as a false positive.", violations.get(0).getViolationMessage());
        // The number of child pages isn't part of the context, so that a false positive mark survives its changes.
        assertEquals("Direct child pages: more than 20", violations.get(0).getViolationContext());
        assertEquals(DocumentationViolationSeverity.WARNING, violations.get(0).getViolationSeverity());
        verify(this.query, times(2)).bindValue("space", "serialized.space");
        verify(this.query, times(2)).setWiki("xwiki");
    }

    @Test
    void checkWhenChildPagesAtMaximum() throws Exception
    {
        assertEquals(0, check(8, 12, WEB_HOME, "documentation", "xs", "user", "like").size());
        assertEquals(0, check(20, 0, WEB_HOME, "documentation", "xs", "user", "like").size());
        assertEquals(0, check(0, 20, WEB_HOME, "documentation", "extensions", "dev", "ext", "sub").size());
    }

    @Test
    void checkWhenPageIsExemptOrCannotHaveChildPages() throws Exception
    {
        // Audience pages list every topic.
        assertEquals(0, check(50, 0, WEB_HOME, "documentation", "xs", "user").size());
        assertEquals(0, check(50, 0, WEB_HOME, "documentation", "extensions", "dev").size());
        // Terminal pages have no child page.
        assertEquals(0, check(50, 0, "like", "documentation", "xs", "user", "like").size());
        assertEquals(0, check(50, 0, "deep", "documentation", "extensions", "user", "ext", "sub").size());
        // Pages outside the documentation tree.
        assertEquals(0, check(50, 0, WEB_HOME, "documentation", "xs", "users", "like").size());
        assertEquals(0, check(50, 0, WEB_HOME, "documentation", "contrib", "user", "like").size());
        assertEquals(0, check(50, 0, WEB_HOME, "Documentation", "xs", "user", "like").size());
        verify(this.queryManager, never()).createQuery(anyString(), anyString());
    }

    @Test
    void checkWhenChildPageCountFails() throws Exception
    {
        when(this.query.execute()).thenThrow(new QueryException("query failed", null, null));

        XWikiDocument document = mock(XWikiDocument.class);
        when(document.getDocumentReference())
            .thenReturn(new DocumentReference("xwiki", List.of("documentation", "xs", "user", "like"), WEB_HOME));
        assertEquals(0, this.check.check(document).size());
        assertEquals("Failed to count the direct child pages of [xwiki:documentation.xs.user.like.WebHome]. Ignoring "
            + "the maximum number of child pages check. Root error cause: [QueryException: query failed]",
            this.logCapture.getMessage(0));
    }

    private List<DocumentationViolation> check(long terminalChildPageCount, long nestedChildPageCount, String name,
        String... spaces) throws Exception
    {
        when(this.query.execute()).thenReturn(List.of(terminalChildPageCount), List.of(nestedChildPageCount));
        XWikiDocument document = mock(XWikiDocument.class);
        when(document.getDocumentReference()).thenReturn(new DocumentReference("xwiki", Arrays.asList(spaces), name));
        return this.check.check(document);
    }
}
