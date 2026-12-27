package io.github.trysac.record_withers_processor;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ServiceLoader;
import javax.annotation.processing.Processor;
import org.junit.jupiter.api.Test;

/** The processor must be discoverable through META-INF/services. */
class ServiceRegistrationTest {

  @Test
  void serviceLoaderFindsTheProcessor() {
    boolean found = false;
    for (Processor processor : ServiceLoader.load(Processor.class)) {
      found |= processor instanceof WithersProcessor;
    }
    assertTrue(found);
  }
}
