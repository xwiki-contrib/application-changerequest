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
package org.xwiki.contrib.changerequest.internal.storage;

import java.util.Date;
import java.util.List;

import javax.inject.Named;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.xwiki.component.internal.ContextComponentManagerProvider;
import org.xwiki.contrib.changerequest.ChangeRequest;
import org.xwiki.contrib.changerequest.ChangeRequestStatus;
import org.xwiki.contrib.changerequest.FileChange;
import org.xwiki.localization.ContextualLocalizationManager;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.model.reference.DocumentReferenceResolver;
import org.xwiki.model.reference.WikiReference;
import org.xwiki.properties.internal.DefaultConverterManager;
import org.xwiki.properties.internal.converter.ArrayListConverter;
import org.xwiki.properties.internal.converter.ConvertUtilsConverter;
import org.xwiki.properties.internal.converter.EnumConverter;
import org.xwiki.test.annotation.ComponentList;
import org.xwiki.test.junit5.mockito.InjectMockComponents;
import org.xwiki.test.junit5.mockito.MockComponent;
import org.xwiki.user.UserReference;
import org.xwiki.user.UserReferenceResolver;
import org.xwiki.user.UserReferenceSerializer;

import com.xpn.xwiki.XWikiContext;
import com.xpn.xwiki.doc.XWikiDocument;
import com.xpn.xwiki.internal.store.StoreConfiguration;
import com.xpn.xwiki.objects.BaseObject;
import com.xpn.xwiki.objects.classes.BaseClass;
import com.xpn.xwiki.test.MockitoOldcore;
import com.xpn.xwiki.test.junit5.mockito.InjectMockitoOldcore;
import com.xpn.xwiki.test.junit5.mockito.OldcoreTest;
import com.xpn.xwiki.test.reference.ReferenceComponentList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.xwiki.contrib.changerequest.internal.storage.ChangeRequestXClassInitializer.AUTHORS_FIELD;
import static org.xwiki.contrib.changerequest.internal.storage.ChangeRequestXClassInitializer.CHANGED_DOCUMENTS_FIELD;
import static org.xwiki.contrib.changerequest.internal.storage.ChangeRequestXClassInitializer.CHANGE_REQUEST_XCLASS;
import static org.xwiki.contrib.changerequest.internal.storage.ChangeRequestXClassInitializer.STALE_DATE_FIELD;
import static org.xwiki.contrib.changerequest.internal.storage.ChangeRequestXClassInitializer.STATUS_FIELD;

/**
 * Tests that {@link DefaultChangeRequestStorageManager} only creates a new version of the change request document when
 * the change request changed. The xobject is a real one, since the result depends on how its properties are stored.
 *
 * @version $Id$
 */
@OldcoreTest
@ReferenceComponentList
@ComponentList({
    ContextComponentManagerProvider.class,
    DefaultConverterManager.class,
    ConvertUtilsConverter.class,
    EnumConverter.class,
    ArrayListConverter.class
})
class SaveUnchangedChangeRequestTest
{
    private static final DocumentReference CHANGE_REQUEST_REFERENCE =
        new DocumentReference("xwiki", "ChangeRequest", "WebHome");

    @InjectMockComponents
    private DefaultChangeRequestStorageManager storageManager;

    @InjectMockitoOldcore
    private MockitoOldcore oldcore;

    @MockComponent
    private StoreConfiguration storeConfiguration;

    @MockComponent
    private UncachedDocumentLoader uncachedDocumentLoader;

    @MockComponent
    private DocumentReferenceResolver<ChangeRequest> changeRequestDocumentReferenceResolver;

    @MockComponent
    private ContextualLocalizationManager contextualLocalizationManager;

    @MockComponent
    @Named("document")
    private UserReferenceResolver<DocumentReference> userReferenceResolver;

    @MockComponent
    private UserReferenceSerializer<String> userReferenceSerializer;

    private UserReference author;

    private UserReference otherAuthor;

    @BeforeEach
    void setup() throws Exception
    {
        XWikiContext context = this.oldcore.getXWikiContext();

        XWikiDocument classDocument = this.oldcore.getSpyXWiki().getDocument(
            new DocumentReference(CHANGE_REQUEST_XCLASS, new WikiReference("xwiki")), context);
        BaseClass xclass = classDocument.getXClass();
        xclass.addStaticListField(STATUS_FIELD, STATUS_FIELD, "draft|merged");
        xclass.addPageField(CHANGED_DOCUMENTS_FIELD, CHANGED_DOCUMENTS_FIELD, 1, true);
        xclass.addUsersField(AUTHORS_FIELD, AUTHORS_FIELD, true);
        xclass.addDateField(STALE_DATE_FIELD, STALE_DATE_FIELD);
        this.oldcore.getSpyXWiki().saveDocument(classDocument, context);

        this.author = mock(UserReference.class, "author");
        this.otherAuthor = mock(UserReference.class, "otherAuthor");
        when(this.userReferenceResolver.resolve(any())).thenReturn(this.author);
        when(this.userReferenceSerializer.serialize(this.author)).thenReturn("XWiki.Author");
        when(this.userReferenceSerializer.serialize(this.otherAuthor)).thenReturn("XWiki.OtherAuthor");
        when(this.changeRequestDocumentReferenceResolver.resolve(any())).thenReturn(CHANGE_REQUEST_REFERENCE);
        when(this.uncachedDocumentLoader.loadForUpdate(CHANGE_REQUEST_REFERENCE))
            .thenAnswer(invocation -> getStoredDocument().clone());
    }

    private XWikiDocument getStoredDocument() throws Exception
    {
        return this.oldcore.getSpyXWiki().getDocument(CHANGE_REQUEST_REFERENCE, this.oldcore.getXWikiContext());
    }

    private List<?> getStoredChangedDocuments() throws Exception
    {
        BaseObject xobject = getStoredDocument().getXObject(CHANGE_REQUEST_XCLASS);
        return xobject.getListValue(CHANGED_DOCUMENTS_FIELD);
    }

    private FileChange createFileChange(String pageName, UserReference fileChangeAuthor)
    {
        FileChange fileChange = mock(FileChange.class);
        when(fileChange.getTargetEntity()).thenReturn(new DocumentReference("xwiki", "Space", pageName));
        when(fileChange.getAuthor()).thenReturn(fileChangeAuthor);
        return fileChange;
    }

    private ChangeRequest createChangeRequest(FileChange... fileChanges)
    {
        ChangeRequest changeRequest = new ChangeRequest()
            .setId("ChangeRequest")
            .setTitle("title")
            .setDescription("description")
            .setCreator(this.author)
            .setStatus(ChangeRequestStatus.DRAFT);
        for (FileChange fileChange : fileChanges) {
            changeRequest.addFileChange(fileChange);
        }
        return changeRequest;
    }

    /**
     * Save the change request with the date of the stored document, as when it has just been loaded.
     */
    private void saveAgain(ChangeRequest changeRequest) throws Exception
    {
        changeRequest.setUpdateDate(getStoredDocument().getDate());
        this.storageManager.save(changeRequest);
    }

    @ParameterizedTest
    @ValueSource(strings = { "Page", "Page=1", "Page|1", "Page, 1" })
    void saveUnchanged(String pageName) throws Exception
    {
        ChangeRequest changeRequest = createChangeRequest(createFileChange(pageName, this.author));
        this.storageManager.save(changeRequest);
        String version = getStoredDocument().getVersion();
        assertEquals(List.of("Space." + pageName), getStoredChangedDocuments());

        saveAgain(changeRequest);

        assertEquals(version, getStoredDocument().getVersion());
    }

    @Test
    void saveUnchangedWithSeveralPagesAndAuthors() throws Exception
    {
        ChangeRequest changeRequest = createChangeRequest(createFileChange("Page1", this.author),
            createFileChange("Page2", this.otherAuthor));
        this.storageManager.save(changeRequest);
        String version = getStoredDocument().getVersion();

        saveAgain(changeRequest);

        assertEquals(version, getStoredDocument().getVersion());
    }

    @Test
    void saveWithNewPage() throws Exception
    {
        ChangeRequest changeRequest = createChangeRequest(createFileChange("Page1", this.author));
        this.storageManager.save(changeRequest);
        String version = getStoredDocument().getVersion();

        changeRequest.addFileChange(createFileChange("Page2", this.author));
        saveAgain(changeRequest);

        assertNotEquals(version, getStoredDocument().getVersion());
        assertEquals(List.of("Space.Page1", "Space.Page2"), getStoredChangedDocuments());
    }
}
