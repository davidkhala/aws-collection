package io.github.davidkhala.aws.spring.core;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import software.amazon.awssdk.auth.credentials.AnonymousCredentialsProvider;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.awscore.client.builder.AwsClientBuilder;
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration;
import software.amazon.awssdk.regions.Region;

class AwsCoreAutoConfigurationTest {

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner()
          .withConfiguration(AutoConfigurations.of(AwsCoreAutoConfiguration.class));

  @Test
  void registersDefaultCredentialsProviderAndProperties() {
    contextRunner.run(context -> {
      assertThat(context).hasSingleBean(AwsCredentialsProvider.class);
      assertThat(context.getBean(AwsCredentialsProvider.class))
          .isInstanceOf(DefaultCredentialsProvider.class);

      AwsProperties props = context.getBean(AwsProperties.class);
      assertThat(props.region()).isEmpty();
      assertThat(props.endpoint()).isEmpty();
      assertThat(props.apiCallTimeout()).isEqualTo(Duration.ofSeconds(30));
      assertThat(props.apiCallAttemptTimeout()).isEqualTo(Duration.ofSeconds(10));
    });
  }

  @Test
  void backsOffWhenCustomCredentialsProviderIsDefined() {
    AwsCredentialsProvider custom = AnonymousCredentialsProvider.create();
    contextRunner
        .withBean("customCredentialsProvider", AwsCredentialsProvider.class, () -> custom)
        .run(context -> {
          assertThat(context).hasSingleBean(AwsCredentialsProvider.class);
          assertThat(context.getBean(AwsCredentialsProvider.class)).isSameAs(custom);
        });
  }

  @Test
  void awsClientSupportAppliesPrecedence() {
    AwsProperties core =
        new AwsProperties(
            "us-west-2",
            "https://core.example.com",
            Duration.ofSeconds(45),
            Duration.ofSeconds(15));
    AwsCredentialsProvider creds = AnonymousCredentialsProvider.create();

    RecordingBuilder serviceOverrides = new RecordingBuilder();
    AwsClientSupport.configure(
        serviceOverrides,
        creds,
        core,
        "ap-east-1",
        "http://localhost:4566",
        Duration.ofSeconds(20),
        Duration.ofSeconds(5));

    assertThat(serviceOverrides.region).isEqualTo(Region.AP_EAST_1);
    assertThat(serviceOverrides.endpoint).isEqualTo(URI.create("http://localhost:4566"));
    assertThat(serviceOverrides.overrideConfig.apiCallTimeout()).contains(Duration.ofSeconds(20));
    assertThat(serviceOverrides.overrideConfig.apiCallAttemptTimeout())
        .contains(Duration.ofSeconds(5));
    assertThat(serviceOverrides.credentialsProvider).isSameAs(creds);

    RecordingBuilder fallbackToCore = new RecordingBuilder();
    AwsClientSupport.configure(fallbackToCore, creds, core, " ", null, null, null);
    assertThat(fallbackToCore.region).isEqualTo(Region.US_WEST_2);
    assertThat(fallbackToCore.endpoint).isEqualTo(URI.create("https://core.example.com"));
    assertThat(fallbackToCore.overrideConfig.apiCallTimeout()).contains(Duration.ofSeconds(45));
    assertThat(fallbackToCore.overrideConfig.apiCallAttemptTimeout())
        .contains(Duration.ofSeconds(15));

    RecordingBuilder sdkDefaultRegion = new RecordingBuilder();
    AwsClientSupport.configure(
        sdkDefaultRegion, creds, new AwsProperties("", "", null, null), null, null, null, null);
    assertThat(sdkDefaultRegion.region).isNull();
    assertThat(sdkDefaultRegion.endpoint).isNull();
    assertThat(sdkDefaultRegion.overrideConfig.apiCallTimeout()).contains(Duration.ofSeconds(30));
    assertThat(sdkDefaultRegion.overrideConfig.apiCallAttemptTimeout())
        .contains(Duration.ofSeconds(10));
  }

  private static final class RecordingBuilder
      implements AwsClientBuilder<RecordingBuilder, Object> {
    Region region;
    URI endpoint;
    AwsCredentialsProvider credentialsProvider;
    ClientOverrideConfiguration overrideConfig;

    @Override
    public RecordingBuilder region(Region region) {
      this.region = region;
      return this;
    }

    @Override
    public RecordingBuilder endpointOverride(URI endpoint) {
      this.endpoint = endpoint;
      return this;
    }

    @Override
    public RecordingBuilder credentialsProvider(
        software.amazon.awssdk.identity.spi.IdentityProvider<
                ? extends software.amazon.awssdk.identity.spi.AwsCredentialsIdentity>
            credentialsProvider) {
      this.credentialsProvider = (AwsCredentialsProvider) credentialsProvider;
      return this;
    }

    @Override
    public RecordingBuilder overrideConfiguration(ClientOverrideConfiguration overrideConfig) {
      this.overrideConfig = overrideConfig;
      return this;
    }

    @Override
    public ClientOverrideConfiguration overrideConfiguration() {
      return overrideConfig;
    }

    @Override
    public RecordingBuilder dualstackEnabled(Boolean dualstackEnabled) {
      return this;
    }

    @Override
    public RecordingBuilder fipsEnabled(Boolean fipsEnabled) {
      return this;
    }

    @Override
    public Object build() {
      return new Object();
    }
  }
}
