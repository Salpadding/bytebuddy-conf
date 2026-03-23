{ pkgs ? import <nixpkgs> {} }:

let
  sapSettingsPath = "/mnt/psf/nvmecased/nix-opt/mvn/sap-settings.xml";
  sapSettingsFile = builtins.path { path = sapSettingsPath; name = "sap-settings.xml"; };

  # Patched mvnd with settings.xml replaced in mvnd-home
  patchedMvnd = pkgs.stdenv.mkDerivation {
    name = "mvnd-patched";
    src = pkgs.mvnd;
    dontUnpack = true;
    installPhase = ''
      cp -r $src $out
      chmod -R u+w $out

      # Replace settings.xml in mvnd-home
      settingsPath="$out/mvnd-home/mvn/conf/settings.xml"
      if [ -f "$settingsPath" ]; then
        rm "$settingsPath"
        cp ${sapSettingsFile} "$settingsPath"
      fi

      # Patch the wrapper script to point to patched mvnd-home
      sed -i "s|${pkgs.mvnd}/mvnd-home|$out/mvnd-home|g" $out/bin/mvnd
    '';
  };


in pkgs.mkShell {
  buildInputs = [
    pkgs.jdk17
    patchedMvnd
  ];

  shellHook = ''
    export JAVA_HOME="${pkgs.jdk17}"
    export JAVA_17_HOME="${pkgs.jdk17}"
    export JAVA_21_HOME="${pkgs.jdk21}"

    echo "Java Home: $JAVA_HOME"
    echo "Java Version: $(java -version 2>&1 | head -1)"
    echo "Maven Settings: ${sapSettingsPath}"
  '';
}
