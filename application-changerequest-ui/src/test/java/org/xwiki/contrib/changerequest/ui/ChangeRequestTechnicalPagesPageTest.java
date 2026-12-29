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
package org.xwiki.contrib.changerequest.ui;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.xwiki.component.util.DefaultParameterizedType;
import org.xwiki.contrib.changerequest.ChangeRequest;
import org.xwiki.contrib.changerequest.FileChange;
import org.xwiki.contrib.changerequest.discussions.references.ChangeRequestCommentReference;
import org.xwiki.contrib.changerequest.discussions.script.ChangeRequestDiscussionScriptService;
import org.xwiki.contrib.changerequest.script.ChangeRequestMergeScriptService;
import org.xwiki.contrib.changerequest.script.ChangeRequestScriptService;
import org.xwiki.contrib.discussions.domain.Discussion;
import org.xwiki.contrib.discussions.domain.Message;
import org.xwiki.contrib.discussions.domain.references.MessageReference;
import org.xwiki.contrib.discussions.script.DiscussionsScriptService;
import org.xwiki.csrf.script.CSRFTokenScriptService;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.properties.converter.Converter;
import org.xwiki.script.service.ScriptService;
import org.xwiki.security.authorization.Right;
import org.xwiki.security.authorization.script.SecurityAuthorizationScriptService;
import org.xwiki.security.authorization.script.internal.RightConverter;
import org.xwiki.security.script.SecurityScriptService;
import org.xwiki.test.annotation.ComponentList;
import org.xwiki.test.page.HTML50ComponentList;
import org.xwiki.test.page.PageTest;
import org.xwiki.test.page.XWikiSyntax21ComponentList;

import com.xpn.xwiki.doc.XWikiDocument;
import com.xpn.xwiki.internal.model.reference.DocumentReferenceConverter;
import com.xpn.xwiki.web.XWikiResponse;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Page tests for the technical pages displaying a part of a change request given in the request parameters.
 *
 * @version $Id$
 */
@ComponentList({
    // Convert the right names and the document references used in the pages.
    DocumentReferenceConverter.class,
    RightConverter.class
})
@HTML50ComponentList
@XWikiSyntax21ComponentList
class ChangeRequestTechnicalPagesPageTest extends PageTest
{
    private static final String CHANGE_REQUEST_ID = "CR1";

    private static final String CHANGE_REQUEST_PARAMETER = "changerequest";

    private static final String TOKEN = "token";

    private static final DocumentReference CHANGE_REQUEST_REFERENCE =
        new DocumentReference("xwiki", List.of("ChangeRequest", "Data", CHANGE_REQUEST_ID), "WebHome");

    private ChangeRequest changeRequest;

    private ChangeRequestScriptService changeRequestService;

    private ChangeRequestMergeScriptService mergeService;

    private ChangeRequestDiscussionScriptService discussionService;

    private DiscussionsScriptService discussionsService;

    private SecurityAuthorizationScriptService authorizationService;

    private XWikiResponse mockResponse;

    @BeforeEach
    void setUp() throws Exception
    {
        when(this.oldcore.getMockContextualAuthorizationManager().hasAccess(Right.SCRIPT)).thenReturn(true);
        when(this.oldcore.getMockContextualAuthorizationManager().hasAccess(eq(Right.SCRIPT), any()))
            .thenReturn(true);

        this.changeRequest = mock(ChangeRequest.class);
        when(this.changeRequest.getId()).thenReturn(CHANGE_REQUEST_ID);

        this.mergeService = mock(ChangeRequestMergeScriptService.class);
        this.discussionService = mock(ChangeRequestDiscussionScriptService.class);
        this.changeRequestService = mock(ChangeRequestScriptService.class);
        when(this.changeRequestService.<ScriptService>get("merge")).thenReturn(this.mergeService);
        when(this.changeRequestService.<ScriptService>get("discussion")).thenReturn(this.discussionService);
        when(this.changeRequestService.getChangeRequest(any())).thenReturn(Optional.empty());
        when(this.changeRequestService.getChangeRequest(CHANGE_REQUEST_ID))
            .thenReturn(Optional.of(this.changeRequest));
        when(this.changeRequestService.getChangeRequestDocumentReference(this.changeRequest))
            .thenReturn(CHANGE_REQUEST_REFERENCE);
        this.componentManager.registerComponent(ScriptService.class, "changerequest", this.changeRequestService);

        this.discussionsService = mock(DiscussionsScriptService.class);
        this.componentManager.registerComponent(ScriptService.class, "discussions", this.discussionsService);

        this.authorizationService = mock(SecurityAuthorizationScriptService.class);
        SecurityScriptService securityService = mock(SecurityScriptService.class);
        when(securityService.<ScriptService>get("authorization")).thenReturn(this.authorizationService);
        this.componentManager.registerComponent(ScriptService.class, "security", securityService);

        CSRFTokenScriptService csrfService = mock(CSRFTokenScriptService.class);
        when(csrfService.isTokenValid(TOKEN)).thenReturn(true);
        this.componentManager.registerComponent(ScriptService.class, "csrf", csrfService);

        this.mockResponse = mock(XWikiResponse.class, RETURNS_DEEP_STUBS);
        this.context.setResponse(this.mockResponse);
        this.context.setAction("get");
        this.request.put("form_token", TOKEN);
    }

    private void setRequestMethod(String method)
    {
        this.request = spy(this.request);
        when(this.request.getMethod()).thenReturn(method);
        this.context.setRequest(this.request);
    }

    private void setCanView(boolean canView)
    {
        when(this.authorizationService.hasAccess(Right.VIEW, CHANGE_REQUEST_REFERENCE)).thenReturn(canView);
    }

    private void render(String pageName) throws Exception
    {
        renderPage(new DocumentReference("xwiki", List.of("ChangeRequest", "Code"), pageName));
    }

    private void verifyForbidden() throws Exception
    {
        verify(this.mockResponse).sendError(403, "You cannot view this change request.");
    }

    private void verifyNoError() throws Exception
    {
        verify(this.mockResponse, never()).sendError(anyInt(), anyString());
    }

    private void prepareConflictRequest()
    {
        this.request.put(CHANGE_REQUEST_PARAMETER, CHANGE_REQUEST_ID);
        this.request.put("filechange", "Space.Page");
    }

    @Test
    void conflictWithoutViewRight() throws Exception
    {
        prepareConflictRequest();
        render("ChangeRequestConflict");

        verifyForbidden();
        verifyNoInteractions(this.mergeService);
    }

    @Test
    void conflictWithViewRight() throws Exception
    {
        setCanView(true);
        when(this.mergeService.getMergeDocumentResult(any(), any())).thenReturn(Optional.empty());
        prepareConflictRequest();
        render("ChangeRequestConflict");

        // No merge result is available in this test.
        verify(this.mockResponse).sendError(500, "Cannot perform merge");
    }

    private void prepareRenderedDiffRequest(String changeRequestId)
    {
        this.request.put(CHANGE_REQUEST_PARAMETER, changeRequestId);
        this.request.put("filechangeId", "filechange-1.1");
        this.request.put("action", "previewImage");
        this.request.put("filename", "image.png");
    }

    @Test
    void renderedDiffWithoutViewRight() throws Exception
    {
        prepareRenderedDiffRequest(CHANGE_REQUEST_ID);
        render("ChangeRequestRenderedDiff");

        verifyForbidden();
        verify(this.changeRequestService, never()).getFileChange(any(), any());
    }

    @Test
    void renderedDiffWithViewRight() throws Exception
    {
        setCanView(true);
        when(this.changeRequestService.getFileChange(any(), any())).thenReturn(Optional.empty());
        prepareRenderedDiffRequest(CHANGE_REQUEST_ID);
        render("ChangeRequestRenderedDiff");

        // The requested file change doesn't exist in this test.
        verify(this.mockResponse).sendError(404, "Cannot find file change");
    }

    @Test
    void renderedDiffWithUnknownChangeRequest() throws Exception
    {
        prepareRenderedDiffRequest("unknown");
        render("ChangeRequestRenderedDiff");

        verify(this.mockResponse).sendError(404, "Cannot find change request");
    }

    @Test
    void fileChangesWithoutViewRight() throws Exception
    {
        this.request.put(CHANGE_REQUEST_PARAMETER, CHANGE_REQUEST_ID);
        render("FileChangeLiveTable");

        verifyForbidden();
        verify(this.changeRequest, never()).getModifiedDocuments();
    }

    @Test
    void fileChangesWithViewRight() throws Exception
    {
        setCanView(true);
        this.request.put(CHANGE_REQUEST_PARAMETER, CHANGE_REQUEST_ID);
        render("FileChangeLiveTable");

        verifyNoError();
        verify(this.changeRequest).getModifiedDocuments();
    }

    private void prepareReviewRequest()
    {
        this.request.put(CHANGE_REQUEST_PARAMETER, CHANGE_REQUEST_ID);
        this.request.put("action", "create");
    }

    @Test
    void reviewWithoutViewRight() throws Exception
    {
        prepareReviewRequest();
        render("ChangeRequestReview");

        verifyForbidden();
        verifyNoInteractions(this.mergeService, this.discussionService);
    }

    @Test
    void reviewWithViewRight() throws Exception
    {
        setCanView(true);
        prepareReviewRequest();
        render("ChangeRequestReview");

        verifyNoError();
        verify(this.discussionService).createChangeRequestReviewsDiscussion(CHANGE_REQUEST_ID);
    }

    private void prepareModalRequest(String changeRequestId)
    {
        this.request.put("getmodal", "1");
        this.request.put(CHANGE_REQUEST_PARAMETER, changeRequestId);
        this.request.put("docChange", "Space.Page");
        this.request.put("manageApprovers", "1");
    }

    @Test
    void saveModalWithoutViewRight() throws Exception
    {
        prepareModalRequest(CHANGE_REQUEST_ID);
        render("SaveChangeRequestModal");

        verifyForbidden();
        verify(this.changeRequest, never()).getLatestFileChangeFor(any());
    }

    @Test
    void saveModalWithoutViewRightAndWithAnotherAction() throws Exception
    {
        prepareModalRequest(CHANGE_REQUEST_ID);
        this.request.put("action", "checkCompatibility");
        render("SaveChangeRequestModal");

        verifyForbidden();
        verify(this.changeRequest, never()).getLatestFileChangeFor(any());
    }

    @Test
    void saveModalWithViewRight() throws Exception
    {
        setCanView(true);
        FileChange fileChange = mock(FileChange.class);
        when(fileChange.getModifiedDocument())
            .thenReturn(new XWikiDocument(new DocumentReference("xwiki", "Space", "Page")));
        when(this.changeRequest.getLatestFileChangeFor(any())).thenReturn(Optional.of(fileChange));
        prepareModalRequest(CHANGE_REQUEST_ID);
        render("SaveChangeRequestModal");

        verifyNoError();
        verify(fileChange).getModifiedDocument();
    }

    @Test
    void saveModalWithoutChangeRequest() throws Exception
    {
        prepareModalRequest("");
        render("SaveChangeRequestModal");

        verifyNoError();
        verify(this.changeRequestService, never()).getChangeRequest(any());
    }

    private void prepareCompatibilityRequest()
    {
        this.request.put("action", "checkCompatibility");
        this.request.put("changeRequestTarget", CHANGE_REQUEST_ID);
        this.request.put("docChange", "Space.Page");
        this.request.put("changeType", "EDITION");
    }

    @Test
    void checkCompatibilityWithoutViewRight() throws Exception
    {
        prepareCompatibilityRequest();
        render("SaveChangeRequestModal");

        verifyForbidden();
        verify(this.changeRequestService, never()).checkDocumentChangeCompatibility(any(), any(), any());
    }

    @Test
    void checkCompatibilityWithViewRight() throws Exception
    {
        setCanView(true);
        prepareCompatibilityRequest();
        render("SaveChangeRequestModal");

        verifyNoError();
        verify(this.changeRequestService).checkDocumentChangeCompatibility(eq(CHANGE_REQUEST_ID), any(), any());
    }

    private void prepareEditorRequest()
    {
        setRequestMethod("POST");
        this.request.put("action", "displayEditor");
        this.request.put("type", "comment");
        this.request.put("changeRequestId", CHANGE_REQUEST_ID);
    }

    @Test
    void commentEditorWithoutViewRight() throws Exception
    {
        prepareEditorRequest();
        render("ChangeRequestDiscussion");

        verifyForbidden();
        verifyNoInteractions(this.discussionService);
    }

    @Test
    void commentEditorWithViewRight() throws Exception
    {
        setCanView(true);
        prepareEditorRequest();
        render("ChangeRequestDiscussion");

        verifyNoError();
        verify(this.discussionService).getOrCreateChangeRequestCommentDiscussion(CHANGE_REQUEST_ID);
    }

    private void prepareMessageRequest(String messageChangeRequestId) throws Exception
    {
        setRequestMethod("GET");
        this.request.put("changeRequestId", CHANGE_REQUEST_ID);
        this.request.put("messageReference", "message");

        Message message = mock(Message.class);
        Discussion discussion = mock(Discussion.class);
        when(message.getDiscussion()).thenReturn(discussion);
        MessageReference messageReference = mock(MessageReference.class);
        @SuppressWarnings("unchecked")
        Converter<MessageReference> converter = mock(Converter.class);
        when(converter.convert(any(), eq("message"))).thenReturn(messageReference);
        this.componentManager.registerComponent(
            new DefaultParameterizedType(null, Converter.class, MessageReference.class), converter);
        when(this.discussionsService.getMessage(messageReference)).thenReturn(message);
        doReturn(new ChangeRequestCommentReference(messageChangeRequestId)).when(this.discussionService)
            .getReference(discussion);
    }

    @Test
    void messageWithoutViewRight() throws Exception
    {
        prepareMessageRequest(CHANGE_REQUEST_ID);
        render("ChangeRequestDiscussion");

        verifyForbidden();
        verifyNoInteractions(this.discussionsService, this.discussionService);
    }

    @Test
    void messageOfAnotherChangeRequest() throws Exception
    {
        setCanView(true);
        prepareMessageRequest("CR2");
        render("ChangeRequestDiscussion");

        verify(this.mockResponse).sendError(404, "Wrong message");
        verify(this.discussionService, never()).getDiffBlockMetadata(any());
    }

    @Test
    void messageWithViewRight() throws Exception
    {
        setCanView(true);
        prepareMessageRequest(CHANGE_REQUEST_ID);
        render("ChangeRequestDiscussion");

        verifyNoError();
        verify(this.discussionService).getDiffBlockMetadata(any());
    }
}
