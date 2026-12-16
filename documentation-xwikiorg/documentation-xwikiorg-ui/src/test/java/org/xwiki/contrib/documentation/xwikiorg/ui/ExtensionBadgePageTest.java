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

import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.rendering.RenderingScriptServiceComponentList;
import org.xwiki.rendering.internal.configuration.DefaultRenderingConfigurationComponentList;
import org.xwiki.rendering.syntax.Syntax;
import org.xwiki.script.service.ScriptService;
import org.xwiki.test.annotation.ComponentList;
import org.xwiki.test.page.HTML50ComponentList;
import org.xwiki.test.page.PageTest;
import org.xwiki.test.page.XWikiSyntax21ComponentList;

import com.xpn.xwiki.doc.XWikiDocument;
import com.xpn.xwiki.objects.BaseObject;
import com.xpn.xwiki.objects.meta.DBListMetaClass;
import com.xpn.xwiki.objects.meta.PageMetaClass;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Page test of the {@code DocApp.Code.ExtensionBadge} UI extension, displaying a badge for each extension id of the
 * {@code DocApp.Code.DocumentationExtensionClass} object of the current page.
 *
 * @version $Id$
 */
@ComponentList({
    DBListMetaClass.class,
    PageMetaClass.class
})
@RenderingScriptServiceComponentList
@DefaultRenderingConfigurationComponentList
@XWikiSyntax21ComponentList
@HTML50ComponentList
class ExtensionBadgePageTest extends PageTest
{
    private static final List<String> CODE_SPACE = List.of("DocApp", "Code");

    private static final DocumentReference EXTENSION_CLASS =
        new DocumentReference("xwiki", CODE_SPACE, "DocumentationExtensionClass");

    private static final String EXTENSIONS_WIKI = "extensions";

    private static final String S3_ID = "org.xwiki.contrib:s3-blob-store";

    private static final String S3_NAME = "S3 Blob Store";

    private static final String S3_QUERY_STRING = "id=org.xwiki.contrib%3As3-blob-store";

    private final QueryScriptServiceStub queryService = new QueryScriptServiceStub(EXTENSIONS_WIKI);

    private final WikiScriptServiceStub wikiService = new WikiScriptServiceStub();

    private String badgeContent;

    @BeforeEach
    void setUp() throws Exception
    {
        loadPage(EXTENSION_CLASS);
        loadPage(new DocumentReference("xwiki", CODE_SPACE, "XWikiOrgMacros"));
        XWikiDocument badgeDocument = loadPage(new DocumentReference("xwiki", CODE_SPACE, "ExtensionBadge"));
        this.badgeContent = badgeDocument.getXObject(new DocumentReference("xwiki", "XWiki", "UIExtensionClass"))
            .getLargeStringValue("content");

        this.componentManager.registerComponent(ScriptService.class, "query", this.queryService);
        this.componentManager.registerComponent(ScriptService.class, "wiki", this.wikiService);

        // The "extensions" wiki is an extension repository, holding the page of the S3 Blob Store extension.
        this.wikiService.getWikis().add(EXTENSIONS_WIKI);
        this.xwiki.saveDocument(this.xwiki.getDocument(
            new DocumentReference(EXTENSIONS_WIKI, "ExtensionCode", "ExtensionClass"), this.context), this.context);
        addExtensionPage(S3_ID, S3_NAME, S3_NAME);
    }

    @Test
    void extensionNameIsDisplayedAndTheIdPassedInTheQueryString() throws Exception
    {
        Elements links = renderBadges("xwiki:" + S3_ID);

        assertEquals(1, links.size());
        assertEquals(S3_NAME, links.get(0).text());
        assertEquals(S3_QUERY_STRING, getQueryString(links.get(0)));
    }

    @Test
    void extensionPageIsFoundFromTheExtensionId() throws Exception
    {
        renderBadges("xwiki:" + S3_ID);

        assertEquals(List.of("where doc.object(ExtensionCode.ExtensionClass).id = :id"),
            this.queryService.getStatements());
        assertEquals(List.of("id=" + S3_ID + "@" + EXTENSIONS_WIKI), this.queryService.getBindings());
    }

    @Test
    void artifactIdIsDisplayedWhenTheExtensionPageIsNotFound() throws Exception
    {
        Elements links = renderBadges("xwiki:org.example:extension");

        assertEquals(1, links.size());
        assertEquals("extension", links.get(0).text());
        assertEquals("id=org.example%3Aextension", getQueryString(links.get(0)));
    }

    @Test
    void specialCharactersInTheExtensionIdAreEscaped() throws Exception
    {
        Elements links = renderBadges("xwiki:a\"]]b{{c~d");

        assertEquals(1, links.size());
        assertEquals("a\"]]b{{c~d", links.get(0).text());
        assertEquals("id=a%22%5D%5Db%7B%7Bc%7Ed", getQueryString(links.get(0)));
    }

    @Test
    void specialCharactersInTheExtensionNameAreEscaped() throws Exception
    {
        String name = "]]{{html}}<img src=x onerror=alert(1)>{{/html}}~";
        addExtensionPage("org.example:evil", "Evil", name);

        Elements links = renderBadges("org.example:evil");

        assertEquals(1, links.size());
        assertEquals(name, links.get(0).text());
        assertTrue(links.get(0).select("img").isEmpty());
    }

    @Test
    void npmPackageNameIsDisplayedWithoutItsScope() throws Exception
    {
        Elements links = renderBadges("npm:@xwiki/platform-uniast-api");

        assertEquals(1, links.size());
        assertEquals("platform-uniast-api", links.get(0).text());
        assertEquals("https://www.npmjs.com/package/@xwiki/platform-uniast-api", links.get(0).attr("href"));
        // NPM packages have no page on extensions.xwiki.org to look for.
        assertTrue(this.queryService.getStatements().isEmpty());
    }

    @Test
    void unscopedNPMPackageNameIsDisplayed() throws Exception
    {
        Elements links = renderBadges("npm:cristal-dsapi");

        assertEquals(1, links.size());
        assertEquals("cristal-dsapi", links.get(0).text());
        assertEquals("https://www.npmjs.com/package/cristal-dsapi", links.get(0).attr("href"));
    }

    @Test
    void specialCharactersInTheNPMIdAreEscaped() throws Exception
    {
        Elements links = renderBadges("npm:a]]b>>c||d~e");

        assertEquals(1, links.size());
        assertEquals("a]]b>>c||d~e", links.get(0).text());
        assertEquals("https://www.npmjs.com/package/a]]b>>c||d~e", links.get(0).attr("href"));
    }

    @Test
    void eachTechnicalIdGetsItsOwnBadge() throws Exception
    {
        Elements links = renderBadges("xwiki:" + S3_ID, "npm:@xwiki/platform-uniast-api", "org.example:extension");

        assertEquals(List.of(S3_NAME, "platform-uniast-api", "extension"), links.eachText());
    }

    private void addExtensionPage(String extensionId, String pageName, String title) throws Exception
    {
        XWikiDocument extensionPage = this.xwiki.getDocument(
            new DocumentReference(EXTENSIONS_WIKI, "Extension", pageName), this.context);
        extensionPage.setTitle(title);
        this.xwiki.saveDocument(extensionPage, this.context);
        this.queryService.getPages().put(extensionId, "Extension." + pageName);
    }

    private String getQueryString(Element link)
    {
        // The "extensions" wiki doesn't exist in the test, so the link parameters are kept as attributes.
        return link.attr("data-xwiki-translated-attribute-querystring");
    }

    private Elements renderBadges(String... extensionIds) throws Exception
    {
        XWikiDocument page = this.xwiki.getDocument(new DocumentReference("xwiki", "Space", "Page"), this.context);
        page.setSyntax(Syntax.XWIKI_2_1);
        page.setContent(this.badgeContent);
        BaseObject extensionObject = page.newXObject(EXTENSION_CLASS, this.context);
        extensionObject.setStringListValue("id", List.of(extensionIds));
        this.xwiki.saveDocument(page, this.context);

        // Make the page the current document, so that $doc is bound to it in the UI extension content.
        this.context.setDoc(page);
        Document document = renderHTMLPage(page);
        return document.select(".documentation-badge a");
    }
}
