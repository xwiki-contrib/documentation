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

import java.io.StringReader;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.xwiki.contrib.documentation.internal.DocumentationHighlights.Highlight;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.rendering.block.Block;
import org.xwiki.rendering.parser.Parser;
import org.xwiki.rendering.renderer.BlockRenderer;
import org.xwiki.rendering.renderer.printer.DefaultWikiPrinter;
import org.xwiki.rendering.wiki.WikiModel;
import org.xwiki.test.annotation.AllComponents;

import com.xpn.xwiki.test.MockitoOldcore;
import com.xpn.xwiki.test.junit5.mockito.InjectMockitoOldcore;
import com.xpn.xwiki.test.junit5.mockito.OldcoreTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Unit tests for {@link DocumentationHighlights}.
 *
 * @version $Id$
 */
@OldcoreTest
@AllComponents
class DocumentationHighlightsTest
{
    private static final DocumentReference PARENT =
        new DocumentReference("wiki", List.of("documentation", "formatting"), "WebHome");

    private static final DocumentReference PRISM =
        new DocumentReference("wiki", List.of("documentation", "formatting", "prism"), "WebHome");

    private static final DocumentReference LOG =
        new DocumentReference("wiki", List.of("documentation", "formatting", "log"), "WebHome");

    @InjectMockitoOldcore
    private MockitoOldcore oldcore;

    @BeforeEach
    void setUp() throws Exception
    {
        // Wiki references (doc:, page:, etc.) are only parsed as such when a WikiModel is available.
        this.oldcore.getMocker().registerMockComponent(WikiModel.class);
    }

    private List<Highlight> getHighlights(String highlights) throws Exception
    {
        Parser parser = this.oldcore.getMocker().getInstance(Parser.class, "xwiki/2.1");
        return this.oldcore.getMocker().<DocumentationHighlights>getInstance(DocumentationHighlights.class)
            .getHighlights(parser.parse(new StringReader(highlights)), PARENT);
    }

    private String render(List<? extends Block> blocks) throws Exception
    {
        BlockRenderer renderer = this.oldcore.getMocker().getInstance(BlockRenderer.class, "xwiki/2.1");
        DefaultWikiPrinter printer = new DefaultWikiPrinter();
        renderer.render(List.<Block>copyOf(blocks), printer);
        return printer.toString();
    }

    @Test
    void getHighlightsFromTheFirstLevelListItems() throws Exception
    {
        List<Highlight> highlights = getHighlights("""
            Text

            * [[Prism>>doc:.prism.WebHome]] syntax
            ** See [[page:documentation/formatting/log]]
            * [[documentation.formatting.log.WebHome]]""");

        // The links of the descriptions don't make highlights.
        assertEquals(2, highlights.size());
        assertEquals(PRISM, highlights.get(0).highlightedPage());
        assertEquals("[[Prism>>doc:.prism.WebHome]] syntax", render(highlights.get(0).ownContent()));
        assertEquals("* See [[page:documentation/formatting/log]]", render(highlights.get(0).descriptionLists()));
        assertEquals(1, highlights.get(0).descriptionCount());
        assertEquals(LOG, highlights.get(1).highlightedPage());
        assertEquals(0, highlights.get(1).descriptionCount());
    }

    @Test
    void getHighlightsWithUntypedRelativeLink() throws Exception
    {
        // The syntax shown in the edit help of the Highlights: a child page of the highlighting page, which, like the
        // rendered link, resolves to the nested page when no terminal page of that name exists.
        assertEquals(new DocumentReference("wiki", List.of("documentation", "formatting", "Page1"), "WebHome"),
            getHighlights("* [[Page 1>>Page1]]").get(0).highlightedPage());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "* [[GitHub>>https://github.com/xwiki]] [[Prism>>doc:.prism.WebHome]]",
        "* [[Usage>>||anchor=\"HUsage\"]] **[[Prism>>doc:.prism.WebHome]]**",
        "* [[Prism>>doc:.prism.WebHome]] [[Log>>doc:.log.WebHome]]",
        // The page link follows another link in the same formatted text.
        "* **[[GitHub>>https://github.com/xwiki]] [[Prism>>doc:.prism.WebHome]]**",
        "* //[[Usage>>||anchor=\"HUsage\"]] and [[Prism>>doc:.prism.WebHome]]//",
        "* **[[GitHub>>https://github.com/xwiki]] [[Prism>>doc:.prism.WebHome]]** [[Log>>doc:.log.WebHome]]"
    })
    void getHighlightsTargetsTheFirstLinkToAPage(String highlights) throws Exception
    {
        Highlight highlight = getHighlights(highlights).get(0);

        assertEquals(PRISM, highlight.highlightedPage());
        assertEquals(".prism.WebHome", highlight.pageLink().getReference().getReference());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "* Just text",
        "* [[XWiki>>https://www.xwiki.org]]",
        "* [[Usage>>||anchor=\"HUsage\"]]",
        "* [[attach:doc:.prism.WebHome@screenshot.png]]"
    })
    void getHighlightsWithoutLinkToAPage(String highlights) throws Exception
    {
        Highlight highlight = getHighlights(highlights).get(0);

        assertNull(highlight.pageLink());
        assertNull(highlight.highlightedPage());
    }

    @Test
    void getHighlightsCountsTheSecondLevelListItemsAsDescriptions() throws Exception
    {
        // Third-level items are part of a description, not descriptions of their own.
        assertEquals(2, getHighlights("""
            * [[Prism>>doc:.prism.WebHome]]
            ** First line
            *** Detail
            *** Other detail
            ** Second line""").get(0).descriptionCount());
    }
}
