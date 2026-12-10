package io.metersphere.functional.controller;

import io.metersphere.functional.domain.FunctionalCaseAttachment;
import io.metersphere.functional.mapper.FunctionalCaseAttachmentMapper;
import io.metersphere.functional.service.FunctionalCaseAttachmentService;
import io.metersphere.sdk.constants.DefaultRepositoryDir;
import io.metersphere.sdk.file.FileRequest;
import io.metersphere.system.config.ShiroConfig;
import io.metersphere.system.service.CommonFileService;
import io.metersphere.system.service.FileService;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import org.apache.shiro.subject.Subject;
import org.apache.shiro.util.AntPathMatcher;
import org.apache.shiro.web.filter.authc.FormAuthenticationFilter;
import org.apache.shiro.web.mgt.DefaultWebSecurityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FunctionalCaseAttachmentAccessTests {

    @Test
    void protectedAttachmentsUseDefaultLoginChainWithoutChangingOtherRoutes() {
        Map<String, String> chains = new ShiroConfig().shiroFilterFactoryBean(new DefaultWebSecurityManager())
                .getFilterChainDefinitionMap();
        for (String prefix : List.of("/attachment", "/review/functional/case")) {
            for (boolean compressed : List.of(false, true)) {
                assertEquals("apikey, csrf, authc", chainFor(chains, prefix + "/download/file/project/image/" + compressed));
            }
            assertEquals("apikey, csrf, authc", chainFor(chains, prefix + "/upload/temp/file"));
        }
        assertEquals("anon", chainFor(chains, "/file/preview/original/member/image"));
        assertEquals("anon", chainFor(chains, "/file/preview/compressed/member/image"));
        assertEquals("anon", chainFor(chains, "/api/doc/share/download/file/project/image"));
        assertEquals("anon", chainFor(chains, "/test-plan/report/preview/md/project/image/true"));
        assertEquals("anon", chainFor(chains, "/test-plan/report/share/detail/history"));
        assertFalse(loginAccepted(mock(Subject.class)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"administrator", "member"})
    void authenticatedUsersKeepDraftAndSavedImageReads(String identity) throws Exception {
        Subject subject = mock(Subject.class, identity);
        when(subject.isAuthenticated()).thenReturn(true);
        when(subject.getPrincipal()).thenReturn(identity);
        assertTrue(loginAccepted(subject));

        var cases = new FunctionalCaseAttachmentController();
        var reviews = new ReviewFunctionalCaseController();
        var attachments = new FunctionalCaseAttachmentService();
        var mapper = mock(FunctionalCaseAttachmentMapper.class);
        var common = mock(CommonFileService.class);
        var files = mock(FileService.class);
        for (Object controller : List.of(cases, reviews)) {
            ReflectionTestUtils.setField(controller, "functionalCaseAttachmentService", attachments);
            ReflectionTestUtils.setField(controller, "commonFileService", common);
        }
        ReflectionTestUtils.setField(attachments, "functionalCaseAttachmentMapper", mapper);
        ReflectionTestUtils.setField(attachments, "commonFileService", common);
        ReflectionTestUtils.setField(attachments, "fileService", files);

        byte[] original = {1, 2};
        byte[] thumbnail = {3};
        var file = new MockMultipartFile("file", "image.png", "image/png", original);
        when(common.uploadTempImgFile(file)).thenReturn("image");
        when(common.getTempFileNameByFileId("image")).thenReturn("image.png");
        when(common.downloadTempImg("image", "image.png", false)).thenReturn(original);
        when(common.downloadTempImg("image", "image.png", true)).thenReturn(thumbnail);
        assertEquals("image", cases.upload(file));
        assertEquals("image", reviews.upload(file));
        assertArrayEquals(original, cases.downloadImgById("project", "image", false).getBody());
        assertArrayEquals(thumbnail, reviews.downloadImgById("project", "image", true).getBody());

        var saved = new FunctionalCaseAttachment();
        saved.setCaseId("case");
        saved.setFileId("image");
        saved.setFileName("image.png");
        when(mapper.selectByExample(any())).thenReturn(List.of(saved));
        when(files.download(any())).thenAnswer(call -> {
            FileRequest request = call.getArgument(0);
            if ((DefaultRepositoryDir.getFunctionalCaseDir("project", "case") + "/image").equals(request.getFolder())) {
                return original;
            }
            assertEquals(DefaultRepositoryDir.getFunctionalCasePreviewDir("project", "case") + "/image", request.getFolder());
            return thumbnail;
        });
        assertArrayEquals(original, reviews.downloadImgById("project", "image", false).getBody());
        assertArrayEquals(thumbnail, cases.downloadImgById("project", "image", true).getBody());
    }

    private static String chainFor(Map<String, String> chains, String path) {
        AntPathMatcher matcher = new AntPathMatcher();
        return chains.entrySet().stream().filter(entry -> matcher.matches(entry.getKey(), path))
                .findFirst().orElseThrow().getValue();
    }

    private static boolean loginAccepted(Subject subject) {
        class LoginFilter extends FormAuthenticationFilter {
            @Override
            protected Subject getSubject(ServletRequest request, ServletResponse response) {
                return subject;
            }

            @Override
            protected boolean isLoginRequest(ServletRequest request, ServletResponse response) {
                return false;
            }

            boolean accepts() {
                return isAccessAllowed(null, null, null);
            }
        }
        return new LoginFilter().accepts();
    }
}
