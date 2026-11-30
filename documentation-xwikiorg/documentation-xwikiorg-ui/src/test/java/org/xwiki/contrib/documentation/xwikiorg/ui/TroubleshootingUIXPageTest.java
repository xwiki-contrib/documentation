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
package org.xwiki.contrib.documentation.xwikiorg.ui;

import java.util.List;
import java.util.Map;

import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.rendering.syntax.Syntax;
import org.xwiki.test.annotation.ComponentList;
import org.xwiki.test.page.HTML50ComponentList;
import org.xwiki.test.page.PageTest;
import org.xwiki.test.page.XWikiSyntax21ComponentList;

import com.xpn.xwiki.doc.XWikiDocument;
import com.xpn.xwiki.objects.BaseObject;
import com.xpn.xwiki.objects.meta.TextAreaMetaClass;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Page test of the {@code DocApp.Code.TroubleshootingUIX} UI extension, displaying the
 * {@code DocApp.Code.TroubleshootingClass} object of the current page in place of its content.
 *
 * @version $Id$
 */
@ComponentList({
    TextAreaMetaClass.class,
    TestDocumentationPropertyMacro.class
})
@XWikiSyntax21ComponentList
@HTML50ComponentList
class TroubleshootingUIXPageTest extends PageTest
{
    private static final List<String> CODE_SPACE = List.of("DocApp", "Code");

    private static final DocumentReference TROUBLESHOOTING_CLASS =
        new DocumentReference("xwiki", CODE_SPACE, "TroubleshootingClass");

    private static final String SYMPTOM = "symptom";

    private static final String CAUSE = "cause";

    private static final String SOLUTION = "solution";

    private static final String VIEW = "view";

    private static final String EDIT = "edit";

    private String uixContent;

    @BeforeEach
    void setUp() throws Exception
    {
        loadPage(TROUBLESHOOTING_CLASS);
        XWikiDocument uixDocument = loadPage(new DocumentReference("xwiki", CODE_SPACE, "TroubleshootingUIX"));
        this.uixContent = uixDocument.getXObject(new DocumentReference("xwiki", "XWiki", "UIExtensionClass"))
            .getLargeStringValue("content");
    }

    @Test
    void fieldsAreDisplayedWithLevelThreeCauseAndSolutionHeadings() throws Exception
    {
        Document document = render(Map.of(SYMPTOM, "Error", CAUSE, "Why", SOLUTION, "Fix"), "", VIEW);

        // The symptom introduces the problem, without heading, as on the existing troubleshooting pages.
        assertEquals(List.of("property:symptom", "h3:Cause", "property:cause", "h3:Solution", "property:solution"),
            getOutline(document));
    }

    @Test
    void emptyFieldsAreNotDisplayed() throws Exception
    {
        Document document = render(Map.of(SYMPTOM, " ", CAUSE, "Why", SOLUTION, ""), "", VIEW);

        assertEquals(List.of("h3:Cause", "property:cause"), getOutline(document));
    }

    @Test
    void nothingIsDisplayedWithoutTroubleshootingObject() throws Exception
    {
        Document document = render(null, "Content", VIEW);

        assertEquals(List.of(), getOutline(document));
    }

    @Test
    void contentEditorIsDisplayedWhileContentIsNotEmpty() throws Exception
    {
        Document document = render(Map.of(SYMPTOM, "Error", CAUSE, "Why", SOLUTION, "Fix"), "Old content", EDIT);

        assertEquals(List.of("h2:Symptom", "h2:Cause", "h2:Solution", "h2:Content"), getHeadings(document));
    }

    @Test
    void contentEditorIsNotDisplayedWhenContentIsEmpty() throws Exception
    {
        Document document = render(Map.of(SYMPTOM, "Error", CAUSE, "Why", SOLUTION, "Fix"), " ", EDIT);

        assertEquals(List.of("h2:Symptom", "h2:Cause", "h2:Solution"), getHeadings(document));
    }

    private List<String> getOutline(Document document)
    {
        return document.select("h2, h3, div.documentationProperty").stream().map(this::describe).toList();
    }

    private List<String> getHeadings(Document document)
    {
        return document.select("h2, h3").stream().map(this::describe).toList();
    }

    private String describe(Element element)
    {
        if (element.hasClass("documentationProperty")) {
            assertEquals("DocApp.Code.TroubleshootingClass", element.attr("data-class"));
            return "property:" + element.attr("data-property");
        }
        return element.tagName() + ':' + element.text();
    }

    private Document render(Map<String, String> fields, String content, String action) throws Exception
    {
        XWikiDocument page = this.xwiki.getDocument(new DocumentReference("xwiki", "Space", "Page"), this.context);
        page.setSyntax(Syntax.XWIKI_2_1);
        page.setContent(content);
        if (fields != null) {
            BaseObject object = page.newXObject(TROUBLESHOOTING_CLASS, this.context);
            fields.forEach(object::setLargeStringValue);
        }
        this.xwiki.saveDocument(page, this.context);

        // Render the UI extension content as the current document, so that $doc is bound to the page.
        XWikiDocument uixPage =
            this.xwiki.getDocument(new DocumentReference("xwiki", "Space", "UIX"), this.context);
        uixPage.setSyntax(Syntax.XWIKI_2_1);
        uixPage.setContent(this.uixContent);
        this.context.setDoc(page);
        this.context.setAction(action);
        return renderHTMLPage(uixPage);
    }
}
