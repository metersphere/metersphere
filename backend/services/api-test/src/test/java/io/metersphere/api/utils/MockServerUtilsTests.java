package io.metersphere.api.utils;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MockServerUtilsTests {

    @ParameterizedTest
    @CsvSource({
            "'', 100001, 100002, /mock-server/100001/100002/users, /users",
            "'', 100001, , /mock-server/100001/users/42, /users/42",
            "/ms, 100001, 100002, /ms/mock-server/100001/100002/files/report%20draft.txt, /files/report%20draft.txt",
            "/ms, 100001, 100002, /ms/mock-server/100001/100002, ''",
            "'', 100001, 100002, /mock-server/100001/100002/, /",
            "'', 100001, 100002, /mock-server/100001/1000020/users, /mock-server/100001/1000020/users",
            "'', 100001, v1.2, /mock-server/100001/v1-2/users, /mock-server/100001/v1-2/users",
            "'', 100001, , /docs/mock-server/100001/users, /docs/mock-server/100001/users",
            "/ms, 100001, 100002, /ms/mock-server/100001/10000%32/users, /users",
            "'', 100001, , /mock-server/10000%31/docs/mock-server/100001/users, /docs/mock-server/100001/users"
    })
    void getUrlSuffix(String contextPath, String projectNum, String apiNum, String requestUri, String expected) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", requestUri);
        request.setContextPath(contextPath);

        String suffix = apiNum == null ? MockServerUtils.getUrlSuffix(request, projectNum)
                : MockServerUtils.getUrlSuffix(request, projectNum, apiNum);
        assertEquals(expected, suffix);
    }
}
