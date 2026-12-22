package com.roucoux.listo.it;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

final class Browser {

    static final String SESSION_COOKIE = "__Host-SESSION";

    private final MockMvc mockMvc;
    private final String address;
    private Cookie session;

    Browser(MockMvc mockMvc, String address) {
        this.mockMvc = mockMvc;
        this.address = address;
    }

    MockHttpServletResponse send(MockHttpServletRequestBuilder request) throws Exception {
        if (session != null) {
            request.cookie(session);
        }
        MockHttpServletResponse response = mockMvc.perform(request.with(csrf()).with(servletRequest -> {
                    servletRequest.setRemoteAddr(address);
                    return servletRequest;
                }))
                .andReturn()
                .getResponse();
        Cookie issued = response.getCookie(SESSION_COOKIE);
        if (issued != null) {
            session = issued.getMaxAge() == 0 ? null : issued;
        }
        return response;
    }

    String cookieHeader() {
        return session == null ? "" : session.getName() + "=" + session.getValue();
    }

    boolean hasSessionCookie() {
        return session != null;
    }

    MockHttpServletResponse get_(String path) throws Exception {
        return send(get(path));
    }

    MockHttpServletResponse post_(String path) throws Exception {
        return send(post(path));
    }

    MockHttpServletResponse post_(String path, String json) throws Exception {
        return send(post(path).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    MockHttpServletResponse put_(String path, String json) throws Exception {
        return send(put(path).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    MockHttpServletResponse patch_(String path, String json) throws Exception {
        return send(patch(path).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    MockHttpServletResponse delete_(String path) throws Exception {
        return send(delete(path));
    }

    MockHttpServletResponse start(String token, String firstName) throws Exception {
        return post_("/enrolments", "{\"token\":\"%s\",\"firstName\":\"%s\"}".formatted(token, firstName));
    }

    MockHttpServletResponse preview(String token) throws Exception {
        return post_("/enrolments/preview", "{\"token\":\"%s\"}".formatted(token));
    }

    MockHttpServletResponse recover(String code) throws Exception {
        return post_("/recovery", "{\"code\":\"%s\"}".formatted(code));
    }

    MockHttpServletResponse register(SoftwareAuthenticator authenticator) throws Exception {
        MockHttpServletResponse options = post_("/webauthn/register/options");
        if (options.getStatus() != 200) {
            return options;
        }
        return post_("/webauthn/register", authenticator.register(options.getContentAsString()));
    }

    MockHttpServletResponse signIn(SoftwareAuthenticator authenticator) throws Exception {
        MockHttpServletResponse options = post_("/webauthn/authenticate/options");
        return post_("/login/webauthn", authenticator.sign(options.getContentAsString()));
    }

    String complete() throws Exception {
        return read(post_("/enrolments/completion"), "$.code");
    }

    static <T> T read(MockHttpServletResponse response, String path) throws Exception {
        return JsonPath.read(response.getContentAsString(), path);
    }
}
