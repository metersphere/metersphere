package io.metersphere.bug.config;

import io.metersphere.plugin.platform.spi.Platform;
import io.metersphere.provider.BaseAssociateCaseProvider;
import io.metersphere.system.service.LicenseService;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Inherited
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@MockitoBean(types = {Platform.class, BaseAssociateCaseProvider.class, LicenseService.class})
public @interface BugManagementTest {
}
