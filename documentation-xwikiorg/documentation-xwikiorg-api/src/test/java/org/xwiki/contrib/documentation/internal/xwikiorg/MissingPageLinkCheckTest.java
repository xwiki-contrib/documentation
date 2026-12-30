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

import java.lang.reflect.Type;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.xwiki.contrib.documentation.DocumentationCheck;
import org.xwiki.contrib.documentation.DocumentationViolation;
import org.xwiki.contrib.documentation.DocumentationViolationSeverity;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.model.reference.LocalDocumentReference;
import org.xwiki.rendering.block.Block;
import org.xwiki.rendering.macro.Macro;
import org.xwiki.rendering.macro.MacroId;
import org.xwiki.rendering.macro.MacroManager;
import org.xwiki.rendering.macro.descriptor.ContentDescriptor;
import org.xwiki.rendering.macro.descriptor.MacroDescriptor;
import org.xwiki.rendering.syntax.Syntax;
import org.xwiki.rendering.wiki.WikiModel;
import org.xwiki.test.LogLevel;
import org.xwiki.test.annotation.AllComponents;
import org.xwiki.test.junit5.LogCaptureExtension;

import com.xpn.xwiki.XWikiException;
import com.xpn.xwiki.doc.XWikiDocument;
import com.xpn.xwiki.objects.BaseObject;
import com.xpn.xwiki.objects.classes.BaseClass;
import com.xpn.xwiki.objects.classes.TextAreaClass;
import com.xpn.xwiki.test.MockitoOldcore;
import com.xpn.xwiki.test.junit5.mockito.InjectMockitoOldcore;
import com.xpn.xwiki.test.junit5.mockito.OldcoreTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link MissingPageLinkCheck}.
 *
 * @version $Id$
 */
@AllComponents
@OldcoreTest
class MissingPageLinkCheckTest
{
    private static final DocumentReference PAGE =
        new DocumentReference("xwiki", List.of("documentation", "xs", "user", "like"), "WebHome");

    private static final LocalDocumentReference APPLICATION_CLASS =
        new LocalDocumentReference(List.of("DocApp", "Code"), "SomeClass");

    private static final LocalDocumentReference COMMENT_CLASS = new LocalDocumentReference("XWiki", "SomeComments");

    @InjectMockitoOldcore
    private MockitoOldcore oldcore;

    @RegisterExtension
    private LogCaptureExtension logCapture = new LogCaptureExtension(LogLevel.WARN);

    private XWikiDocument document;

    @BeforeEach
    void setUp() throws Exception
    {
        // Wiki references (doc:, page:, etc.) are only parsed as such when a WikiModel is available.
        this.oldcore.getMocker().registerMockComponent(WikiModel.class);

        MacroManager macroManager = this.oldcore.getMocker().registerMockComponent(MacroManager.class);
        mockMacro("info", Block.LIST_BLOCK_TYPE, macroManager);
        mockMacro("code", String.class, macroManager);

        save(new DocumentReference("xwiki", List.of("documentation", "xs", "user", "existing"), "WebHome"));
        save(new DocumentReference("xwiki", List.of("documentation", "xs", "user", "like", "child"), "WebHome"));
        save(new DocumentReference("extensions", List.of("Extension", "Existing"), "WebHome"));
        for (LocalDocumentReference reference : List.of(APPLICATION_CLASS, COMMENT_CLASS)) {
            XWikiDocument classDocument = new XWikiDocument(new DocumentReference(reference, PAGE.getWikiReference()));
            BaseClass xclass = classDocument.getXClass();
            xclass.addTextAreaField("faq", "FAQ", 80, 5);
            xclass.addTextAreaField("reason", "Reason", 80, 5, TextAreaClass.ContentType.PURE_TEXT);
            xclass.addPageField("page", "Page", 30);
            xclass.addPageField("pages", "Pages", 30, true);
            this.oldcore.getSpyXWiki().saveDocument(classDocument, this.oldcore.getXWikiContext());
        }

        this.document = new XWikiDocument(PAGE);
        this.document.setSyntax(Syntax.XWIKI_2_1);
    }

    @Test
    void checkWhenContentLinksToMissingPages() throws Exception
    {
        this.document.setContent(String.join("\n\n",
            "[[Document>>doc:documentation.xs.user.missing-doc.WebHome]]",
            "[[Untyped>>missing-untyped]]",
            "[[Page>>page:documentation/xs/user/missing-page]]",
            "[[Space>>space:documentation.xs.user.missing-space]]",
            "[[Anchor of a missing page>>doc:missing-with-anchor||anchor=\"HSection\"]]",
            "[[Other wiki>>doc:extensions:Extension.Missing.WebHome]]",
            "[[Reported once>>missing-untyped]]"));

        assertMissingPages("documentation.xs.user.missing-doc.WebHome", "missing-untyped",
            "documentation/xs/user/missing-page", "documentation.xs.user.missing-space", "missing-with-anchor",
            "extensions:Extension.Missing.WebHome");
    }

    @Test
    void checkWhenContentHasNoLinkToMissingPages() throws Exception
    {
        this.document.setContent(String.join("\n\n",
            "[[Document>>doc:documentation.xs.user.existing.WebHome]]",
            "[[Child>>.child.WebHome]]",
            "[[Page>>page:documentation/xs/user/existing]]",
            "[[Space>>space:documentation.xs.user.existing]]",
            "[[Other wiki>>doc:extensions:Extension.Existing.WebHome]]",
            "[[Anchor of the page>>||anchor=\"HSection\"]]",
            "[[URL>>https://www.example.org/missing]]",
            "[[Email>>mailto:missing@example.org]]",
            "[[Attachment>>attach:documentation.xs.user.missing.WebHome@file.png]]",
            "{{code}}[[Code>>missing]]{{/code}}"));

        assertMissingPages();
    }

    @Test
    void checkInsideMacros() throws Exception
    {
        this.document.setContent("{{info}}[[Info>>missing-info]]{{/info}}");

        assertMissingPages("missing-info");
    }

    @Test
    void checkPropertiesOfTheApplication() throws Exception
    {
        BaseObject object = this.document.newXObject(APPLICATION_CLASS, this.oldcore.getXWikiContext());
        object.setLargeStringValue("faq", "[[FAQ>>missing-faq]] {{info}}[[Info>>missing-info]]{{/info}}");
        object.setLargeStringValue("reason", "[[Not wiki content>>missing-reason]]");
        object.setStringValue("page", "documentation.xs.user.missing.WebHome");
        object.setStringListValue("pages",
            Arrays.asList("documentation.xs.user.existing.WebHome", "documentation.xs.user.missing-item.WebHome"));
        // A removed xobject.
        this.document.removeXObject(this.document.newXObject(APPLICATION_CLASS, this.oldcore.getXWikiContext()));

        assertMissingPages("missing-faq", "missing-info", "documentation.xs.user.missing.WebHome",
            "documentation.xs.user.missing-item.WebHome");
    }

    @Test
    void ignorePropertiesNotBelongingToTheApplication() throws Exception
    {
        BaseObject object = this.document.newXObject(COMMENT_CLASS, this.oldcore.getXWikiContext());
        object.setLargeStringValue("faq", "[[Comment>>missing]]");
        object.setStringValue("page", "missing");

        assertMissingPages();
    }

    @Test
    void checkWhenExistenceCannotBeChecked() throws Exception
    {
        doThrow(new XWikiException(0, 0, "check failed")).when(this.oldcore.getSpyXWiki()).exists(
            eq(new DocumentReference("xwiki", "Failing", "WebHome")), any());
        this.document.setContent("[[Failing>>doc:Failing.WebHome]] [[Missing>>doc:Missing.WebHome]]");

        assertMissingPages("Missing.WebHome");
        assertEquals("Failed to check if the page [xwiki:Failing.WebHome] exists. Ignoring Missing Page Link check "
            + "for it. Root error cause: [XWikiException: Error number 0 in 0: check failed]",
            this.logCapture.getMessage(0));
    }

    private void assertMissingPages(String... references) throws Exception
    {
        DocumentationCheck check =
            this.oldcore.getMocker().getInstance(DocumentationCheck.class, "missingPageLink");
        List<DocumentationViolation> violations = check.check(this.document);
        assertEquals(Arrays.stream(references).map(reference -> "Link reference: [" + reference + "]").toList(),
            violations.stream().map(DocumentationViolation::getViolationContext).toList());
        for (DocumentationViolation violation : violations) {
            assertEquals("Documentation pages must not link to a page that doesn't exist: fix the link, or remove it.",
                violation.getViolationMessage());
            assertEquals(DocumentationViolationSeverity.WARNING, violation.getViolationSeverity());
        }
    }

    private void mockMacro(String id, Type contentType, MacroManager macroManager) throws Exception
    {
        Macro<?> macro = mock(Macro.class);
        MacroDescriptor descriptor = mock(MacroDescriptor.class);
        ContentDescriptor contentDescriptor = mock(ContentDescriptor.class);
        when(contentDescriptor.getType()).thenReturn(contentType);
        when(descriptor.getContentDescriptor()).thenReturn(contentDescriptor);
        when(macro.getDescriptor()).thenReturn(descriptor);
        doReturn(macro).when(macroManager).getMacro(new MacroId(id));
    }

    private void save(DocumentReference reference) throws Exception
    {
        this.oldcore.getSpyXWiki().saveDocument(new XWikiDocument(reference), this.oldcore.getXWikiContext());
    }
}
