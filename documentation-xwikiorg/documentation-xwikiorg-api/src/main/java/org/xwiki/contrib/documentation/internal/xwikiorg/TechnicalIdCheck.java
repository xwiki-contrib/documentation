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

import org.apache.commons.lang3.StringUtils;
import org.xwiki.component.annotation.Component;
import org.xwiki.contrib.documentation.DocumentationCheck;
import org.xwiki.contrib.documentation.DocumentationViolation;
import org.xwiki.contrib.documentation.DocumentationViolationSeverity;
import org.xwiki.model.reference.LocalDocumentReference;

import com.xpn.xwiki.doc.XWikiDocument;
import com.xpn.xwiki.objects.BaseObject;

/**
 * Verifies that a documentation page has a Technical ID (the {@code id} property of its
 * {@code DocApp.Code.DocumentationExtensionClass} object): the id of the extension or of the npm package whose code it
 * documents, which links the page to the extension, for example to display the extension to install. Since XWiki is
 * made of extensions, every page documents the code of some extension, the installation pages included (for example
 * the WAR or the Debian packages).
 * <p>
 * Only a warning is reported, since a few pages document no XWiki code at all, for example the configuration of a
 * reverse proxy in front of XWiki. No rule (such as the type or the location of the page) tells them apart from the
 * pages missing their Technical ID, so an administrator marks their warnings as false positives.
 *
 * @version $Id$
 * @since 1.23
 */
@Component
@Singleton
@Named("technicalId")
public class TechnicalIdCheck implements DocumentationCheck
{
    private static final LocalDocumentReference EXTENSION_CLASS_REFERENCE =
        new LocalDocumentReference(List.of("DocApp", "Code"), "DocumentationExtensionClass");

    private static final String MESSAGE = "Documentation pages should have a Technical ID: the id of the extension or "
        + "npm package whose code they document, such as \"xwiki:org.xwiki.platform:xwiki-platform-icon-macro\" or "
        + "\"npm:@xwiki/cristal-dsapi\". Only when the page documents no XWiki code at all (for example the "
        + "configuration of a reverse proxy) can an administrator mark this warning as a false positive.";

    /**
     * The edit form only displays the Technical ID field when the page has the object holding it, which pages created
     * before this object was added to the templates don't have.
     */
    private static final String NO_OBJECT_MESSAGE = MESSAGE + " The page has no "
        + "DocApp.Code.DocumentationExtensionClass object to hold it: add one with the object editor.";

    /**
     * The same context whether the object is missing or empty, so that a false positive mark survives adding an empty
     * object.
     */
    private static final String CONTEXT = "Technical ID: []";

    @Override
    public List<DocumentationViolation> check(XWikiDocument document)
    {
        BaseObject object = document.getXObject(EXTENSION_CLASS_REFERENCE);
        if (object == null) {
            return List.of(
                new DocumentationViolation(NO_OBJECT_MESSAGE, CONTEXT, DocumentationViolationSeverity.WARNING));
        }
        List<?> ids = object.getListValue("id");
        if (ids == null || ids.stream().allMatch(id -> StringUtils.isBlank(String.valueOf(id)))) {
            return List.of(new DocumentationViolation(MESSAGE, CONTEXT, DocumentationViolationSeverity.WARNING));
        }
        return List.of();
    }
}
