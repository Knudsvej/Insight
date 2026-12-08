package dk.insight;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "pension")
public record PensionProperties(List<String> rules) {
}
