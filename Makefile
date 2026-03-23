MVND := mvnd
java_src_files = $(shell find core/src -type f -name '*.java')

jar := $(abspath core/target/bytebuddy-conf.jar)

dist: $(jar) FORCE
	$(MVND) -pl hack package -DskipTests

$(jar): $(java_src_files)
	$(MVND) -pl core package -DskipTests
	cd core/target; cp bytebuddy-conf-core*SNAPSHOT.jar $(jar)

test: dist
	$(JAVA_HOME)/bin/java -javaagent:$(jar) -Dorg.example.bytebuddy.conf.config=$(abspath local/agent.yaml) \
		org.example.bytebuddy.conf.TestMain

test-java21: dist
	export JAVA_HOME=$(JAVA_21_HOME); $(MAKE) test

install: $(jar)
	cp $(jar) /mnt/psf/nvmecased/nix-opt/patched/

.PHONY: FORCE
