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

import jakarta.inject.Named;
import jakarta.inject.Singleton;

import org.xwiki.component.annotation.Component;
import org.xwiki.contrib.documentation.DocumentationCheck;
import org.xwiki.contrib.documentation.DocumentationViolation;
import org.xwiki.contrib.documentation.DocumentationViolationSeverity;

import com.xpn.xwiki.doc.XWikiDocument;

/**
 * Verify that a documentation page is not nested too deeply in the navigation tree: it should be at most 6 levels
 * below its audience page ({@code documentation.<xs|extensions>.<user|admin|dev>}), deeper pages being hard to find.
 * A page located right under the audience page (a top-level page) is at level 1, and each nesting adds a level. Only
 * a warning is reported since the Documentation Guide states this as a recommendation, not as a rule. The pages
 * located outside the documentation tree aren't checked: {@link LocationCheck} reports them.
 *
 * @version $Id$
 * @since 1.22
 */
@Component
@Singleton
@Named("depth")
public class DepthCheck implements DocumentationCheck
{
    private static final int MAX_DEPTH = 6;


    @Override
    public List<DocumentationViolation> check(XWikiDocument document)
    {
        int depth = TopLevelPageCheck.getLevel(document.getDocumentReference());
        if (depth > MAX_DEPTH) {
            return List.of(new DocumentationViolation(String.format(
                "Documentation pages should be at most %s levels below the User, Administrator or Developer "
                    + "Documentation page, since deeper pages are hard to find. Check that the levels above the page "
                    + "are not artificial, i.e. that they group pages by subject rather than by kind of page.",
                MAX_DEPTH),
                String.format("Level: [%s]", depth), DocumentationViolationSeverity.WARNING));
        }
        return List.of();
    }
}
