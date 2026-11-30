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

import org.junit.jupiter.api.Test;
import org.xwiki.contrib.documentation.DocumentationViolation;
import org.xwiki.contrib.documentation.DocumentationViolationSeverity;
import org.xwiki.model.reference.LocalDocumentReference;
import org.xwiki.test.junit5.mockito.ComponentTest;
import org.xwiki.test.junit5.mockito.InjectMockComponents;

import com.xpn.xwiki.doc.XWikiDocument;
import com.xpn.xwiki.objects.BaseObject;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link TechnicalIdCheck}.
 *
 * @version $Id$
 */
@ComponentTest
class TechnicalIdCheckTest
{
    private static final String MESSAGE_START = "Documentation pages should have a Technical ID: the id of the "
        + "extension or npm package whose code they document";

    @InjectMockComponents
    private TechnicalIdCheck check;

    private List<DocumentationViolation> check(boolean hasObject, List<String> ids)
    {
        XWikiDocument document = mock(XWikiDocument.class);
        if (hasObject) {
            BaseObject object = mock(BaseObject.class);
            when(object.getListValue("id")).thenReturn(ids);
            when(document.getXObject(
                new LocalDocumentReference(List.of("DocApp", "Code"), "DocumentationExtensionClass")))
                .thenReturn(object);
        }
        return this.check.check(document);
    }

    private static DocumentationViolation assertSingleWarning(List<DocumentationViolation> violations)
    {
        assertEquals(1, violations.size());
        DocumentationViolation violation = violations.get(0);
        assertTrue(violation.getViolationMessage().startsWith(MESSAGE_START), violation.getViolationMessage());
        assertEquals("Technical ID: []", violation.getViolationContext());
        assertEquals(DocumentationViolationSeverity.WARNING, violation.getViolationSeverity());
        return violation;
    }

    @Test
    void checkWhenTechnicalIdIsFilled()
    {
        assertEquals(List.of(), check(true, List.of("xwiki:org.xwiki.platform:xwiki-platform-icon-macro")));
        assertEquals(List.of(), check(true, List.of("", "npm:@xwiki/cristal-dsapi")));
    }

    @Test
    void checkWhenTechnicalIdIsEmpty()
    {
        assertSingleWarning(check(true, List.of()));
        assertSingleWarning(check(true, Arrays.asList("", "  ")));
        DocumentationViolation violation = assertSingleWarning(check(true, null));
        assertTrue(violation.getViolationMessage().endsWith("can an administrator mark this warning as a false positive."));
    }

    @Test
    void checkWhenNoExtensionObject()
    {
        DocumentationViolation violation = assertSingleWarning(check(false, null));
        assertTrue(violation.getViolationMessage().endsWith(
            "The page has no DocApp.Code.DocumentationExtensionClass object to hold it: add one with the object "
                + "editor."));
    }
}
