#!/usr/bin/env bash
set -e
cd "$(dirname "$0")/.."
OUT=$(mktemp -d)
trap 'rm -rf "$OUT"' EXIT
mapfile -d '' -t CORE < <(find src/main/java/br/com/mineflux/core -name '*.java' -print0 | sort -z)
javac -encoding UTF-8 -d "$OUT" "${CORE[@]}" tools/NexusBloomTest.java tools/CoreTest.java tools/ArcanaSim.java tools/NexusDistrictsTest.java tools/MineSectionsTest.java tools/NexusOreRouteTest.java tools/FirstExpeditionTest.java tools/RamalInterrompidoTest.java tools/StrataSampleTest.java tools/HubRouteQA.java tools/ToolBalanceTest.java tools/MineDynamicsTimingTest.java tools/ProgressionPaceTest.java tools/NexusJourneyTest.java tools/NexusMarketDockTest.java tools/ArcanaPedestalFlowTest.java tools/ReceiptJourneyTest.java tools/ExtractionDecisionTest.java tools/ExtractionJourneyTest.java tools/ExtractionHudSpaceTest.java tools/MineWayfindingTest.java src/main/java/br/com/mineflux/client/WorkshopPreview.java tools/WorkshopPreviewTest.java tools/BuildComparisonTest.java tools/InvestmentJourneyTest.java tools/PresetComparisonTest.java tools/ArcanaDeckPreviewTest.java tools/MineAccessPlanTest.java tools/MineAdmissionTest.java tools/NextMineJourneyTest.java src/main/java/br/com/mineflux/client/MinePlannerLayout.java tools/MinePlannerLayoutTest.java tools/GuideLayoutTest.java tools/HudViewportTest.java tools/WorkshopComparisonLayoutTest.java src/main/java/br/com/mineflux/client/RoundPanelLayout.java tools/RoundPanelLayoutTest.java tools/SessionJourneyTest.java src/main/java/br/com/mineflux/client/NexusResumeHint.java tools/NexusResumeHintTest.java tools/NexusServiceAdviceTest.java tools/ExpeditionResumeTest.java src/main/java/br/com/mineflux/client/ArcanaHudHint.java tools/ArcanaRevealOutcomeTest.java tools/ArcanaFieldJourneyTest.java tools/ArcanaHudHintTest.java src/main/java/br/com/mineflux/client/MineBriefingHint.java tools/MineBriefingHintTest.java tools/VeinRingBriefingTest.java tools/MineBriefingJourneyTest.java src/main/java/br/com/mineflux/client/MinePlannerInput.java tools/MinePlannerInputTest.java src/main/java/br/com/mineflux/client/HudActionHint.java tools/HudActionHintTest.java tools/ExpeditionOverviewTest.java tools/NexusExpeditionAcceptanceTest.java tools/IronPulseTest.java tools/DuoCancellationTest.java
javac -encoding UTF-8 -cp "$OUT" -d "$OUT" tools/InterfaceLanguageTest.java tools/MineRoundViewportTest.java tools/NexusHudSpaceTest.java tools/ProgressStripTest.java tools/LivingNexusSignsTest.java tools/LivingNexusCanopyTest.java tools/LivingNexusMotionTest.java tools/LivingArchitectureTest.java tools/PortalFieldworkTest.java
javac -encoding UTF-8 -cp "$OUT" -d "$OUT" tools/InfinityTest.java tools/GauntletReadoutTest.java tools/GauntletAppearanceTest.java tools/GauntletRigStateTest.java tools/GemTraceBudgetTest.java tools/GauntletChoreographyTest.java tools/GauntletGalleryTest.java tools/ConfirmedGestureTest.java tools/PowerFieldTest.java tools/StoneReceiptTest.java
javac -encoding UTF-8 -cp "$OUT" -d "$OUT" tools/SynergyEncounterTest.java
java -cp "$OUT" SynergyEncounterTest
# Actual pure Estalo domain, wire and presentation, not a real Minecraft client.
javac -encoding UTF-8 -cp "$OUT" -d "$OUT" tools/fixtures/estalo/{SnapPresentationTest,SnapFieldTest,SnapProtocolTest}.java
java -cp "$OUT" SnapPresentationTest
java -cp "$OUT" SnapFieldTest
java -cp "$OUT" br.com.mineflux.core.SnapProtocolTest
bash tools/test_snap_adapter_contract.sh
# Pure Ascension behavior/lease and actual pose data; not a graphical client.
javac -encoding UTF-8 -cp "$OUT" -d "$OUT" src/main/java/br/com/mineflux/ascension/AscensionGate.java src/main/java/br/com/mineflux/client/guardian/{GuardianGeometry,GuardianPose,AscensionSilhouette,AscensionPactGlyph}.java tools/{AscensionEncounterTest,AscensionGateTest,AscensionLeaseEntryTest,AscensionVisualTest,AscensionDispatchTest}.java
for c in AscensionEncounterTest AscensionGateTest AscensionLeaseEntryTest AscensionVisualTest AscensionDispatchTest; do
  java -cp "$OUT" "$c"
done

javac -encoding UTF-8 -cp "$OUT" -d "$OUT" src/test/java/br/com/mineflux/core/SanctuaryVisualStateTest.java tools/fixtures/sanctuary/SanctuaryCrossQA.java
java -cp "$OUT" br.com.mineflux.core.SanctuaryVisualStateTest
java -cp "$OUT" SanctuaryCrossQA
javac -encoding UTF-8 -cp "$OUT" -d "$OUT" tools/SanctuaryTrialTest.java tools/SanctuaryVariantsTest.java tools/SanctuaryClockContractTest.java
java -cp "$OUT" SanctuaryTrialTest
java -cp "$OUT" SanctuaryVariantsTest
java -cp "$OUT" SanctuaryClockContractTest
javac -encoding UTF-8 -cp "$OUT" -d "$OUT" tools/GuardianEncounterTest.java
java -cp "$OUT" GuardianEncounterTest
javac -encoding UTF-8 -cp "$OUT" -d "$OUT" tools/ConfluenceTrialTest.java
java -cp "$OUT" ConfluenceTrialTest
java -cp "$OUT" InfinityTest
java -cp "$OUT" GauntletReadoutTest
java -cp "$OUT" GauntletAppearanceTest
java -cp "$OUT" GauntletRigStateTest
java -cp "$OUT" GauntletChoreographyTest
java -cp "$OUT" GauntletGalleryTest
java -cp "$OUT" GemTraceBudgetTest
java -cp "$OUT" ConfirmedGestureTest
java -cp "$OUT" PowerFieldTest
java -cp "$OUT" StoneReceiptTest
javac -encoding UTF-8 -cp "$OUT" -d "$OUT" tools/GemMasteryTest.java tools/JointGemTransactionQA.java
java -cp "$OUT" GemMasteryTest
java -cp "$OUT" JointGemTransactionQA
python3 tools/validate_power_atlas.py
python3 tools/validate_glove_mesh.py
python3 tools/validate_cast_field.py
javac -encoding UTF-8 -cp "$OUT" -d "$OUT" src/main/java/br/com/mineflux/update/UpdateArtifact.java src/main/java/br/com/mineflux/update/UpdateInstaller.java src/main/java/br/com/mineflux/update/UpdateTransactionPruner.java tools/UpdateArtifactTest.java tools/UpdateInstallerTest.java tools/UpdateTransactionPrunerTest.java
java -cp "$OUT" UpdateArtifactTest
java -cp "$OUT" br.com.mineflux.update.UpdateInstallerTest
java -cp "$OUT" br.com.mineflux.update.UpdateTransactionPrunerTest
javac -encoding UTF-8 -cp "$OUT" -d "$OUT" tools/ResonanceTest.java
java -cp "$OUT" ResonanceTest
javac -encoding UTF-8 -cp "$OUT" -d "$OUT" tools/FirstPulseTest.java
java -cp "$OUT" FirstPulseTest
javac -encoding UTF-8 -cp "$OUT" -d "$OUT" tools/ArsenalMotionTest.java
java -cp "$OUT" ArsenalMotionTest
java -cp "$OUT" InterfaceLanguageTest
mkdir -p "$OUT/mineflux/maps"
cp src/main/resources/mineflux/maps/nexus-v{29,30,31,32,33,34,35,36,37,38,39,40,41}.b64 "$OUT/mineflux/maps/"
javac -encoding UTF-8 -cp "$OUT" -d "$OUT" tools/NexusTreeWalkTest.java
java -cp "$OUT" br.com.mineflux.core.NexusTreeWalkTest
javac -encoding UTF-8 -cp "$OUT" -d "$OUT" tools/NexusGallery41Test.java
java -Xmx512m -cp "$OUT" br.com.mineflux.core.NexusGallery41Test
java -cp "$OUT" CoreTest "$@"
java -cp "$OUT" DuoCancellationTest
java -cp "$OUT" NexusBloomTest
java -cp "$OUT" ArcanaSim
java -cp "$OUT" NexusDistrictsTest
java -cp "$OUT" MineSectionsTest
java -cp "$OUT" br.com.mineflux.core.NexusOreRouteTest
java -cp "$OUT" FirstExpeditionTest
java -cp "$OUT" RamalInterrompidoTest
java -cp "$OUT" StrataSampleTest
java -cp "$OUT" ToolBalanceTest
java -cp "$OUT" MineDynamicsTimingTest
java -cp "$OUT" ProgressionPaceTest
javac -encoding UTF-8 -cp "$OUT" -d "$OUT" tools/RankZeroProgressionTest.java
java -cp "$OUT" RankZeroProgressionTest
javac -encoding UTF-8 -cp "$OUT" -d "$OUT" tools/HiddenNexusDiscoveryTest.java
java -cp "$OUT" HiddenNexusDiscoveryTest
java -cp "$OUT" HubRouteQA
javac -encoding UTF-8 -cp "$OUT" -d "$OUT" tools/ProgressionNpcRepairTest.java tools/HubStorageProtectionTest.java
java -cp "$OUT" ProgressionNpcRepairTest
java -cp "$OUT" HubStorageProtectionTest

java -cp "$OUT" br.com.mineflux.core.NexusJourneyTest
java -cp "$OUT" NexusMarketDockTest
java -cp "$OUT" ArcanaPedestalFlowTest
java -cp "$OUT" ReceiptJourneyTest

java -cp "$OUT" ExtractionDecisionTest
java -cp "$OUT" ExtractionJourneyTest
javac -encoding UTF-8 -cp "$OUT" -d "$OUT" tools/RimRescueTest.java
java -cp "$OUT" RimRescueTest
java -cp "$OUT" ExtractionHudSpaceTest
java -cp "$OUT" MineWayfindingTest
java -cp "$OUT" BuildComparisonTest
java -cp "$OUT" br.com.mineflux.client.WorkshopPreviewTest
java -cp "$OUT" PresetComparisonTest
java -cp "$OUT" br.com.mineflux.client.InvestmentJourneyTest
java -cp "$OUT" ArcanaDeckPreviewTest
java -cp "$OUT" MineAccessPlanTest
java -cp "$OUT" MineAdmissionTest
javac -encoding UTF-8 -cp "$OUT" -d "$OUT" tools/FoundryTest.java
java -cp "$OUT" FoundryTest
javac -encoding UTF-8 -cp "$OUT" -d "$OUT" tools/DuoProgressTest.java
java -cp "$OUT" DuoProgressTest
java -cp "$OUT" NextMineJourneyTest
java -cp "$OUT" MinePlannerLayoutTest
java -cp "$OUT" GuideLayoutTest
java -cp "$OUT" HudViewportTest
java -cp "$OUT" WorkshopComparisonLayoutTest
java -cp "$OUT" br.com.mineflux.client.RoundPanelLayoutTest
java -cp "$OUT" br.com.mineflux.client.SessionJourneyTest
java -cp "$OUT" NexusResumeHintTest
java -cp "$OUT" NexusServiceAdviceTest
java -cp "$OUT" ExpeditionResumeTest
java -cp "$OUT" ArcanaRevealOutcomeTest
java -cp "$OUT" ArcanaFieldJourneyTest
java -cp "$OUT" ArcanaHudHintTest
java -cp "$OUT" MineBriefingHintTest
java -cp "$OUT" VeinRingBriefingTest
java -cp "$OUT" MineBriefingJourneyTest
java -cp "$OUT" MinePlannerInputTest
java -cp "$OUT" HudActionHintTest
java -cp "$OUT" ExpeditionOverviewTest
java -cp "$OUT" NexusExpeditionAcceptanceTest
java -cp "$OUT" IronPulseTest
java -cp "$OUT" MineRoundViewportTest
javac -encoding UTF-8 -cp "$OUT" -d "$OUT" src/main/java/br/com/mineflux/client/ArcanaRevealMotion.java src/main/java/br/com/mineflux/client/PerformanceLayout.java tools/ClientPresentationTest.java
java -cp "$OUT" br.com.mineflux.client.ClientPresentationTest
javac -encoding UTF-8 -cp "$OUT" -d "$OUT" tools/R1WayfindingTest.java tools/R1ProgressionReadoutTest.java
java -cp "$OUT" R1ProgressionReadoutTest
java -cp "$OUT" R1WayfindingTest
java -cp "$OUT" NexusHudSpaceTest
java -cp "$OUT" ProgressStripTest
java -cp "$OUT" LivingNexusSignsTest
java -cp "$OUT" LivingNexusCanopyTest
java -cp "$OUT" LivingNexusMotionTest
javac -encoding UTF-8 -cp "$OUT" -d "$OUT" tools/TreeArrivalTest.java
java -cp "$OUT" TreeArrivalTest
java -cp "$OUT" br.com.mineflux.core.LivingArchitectureTest
java -cp "$OUT" br.com.mineflux.core.PortalFieldworkTest
javac -encoding UTF-8 -cp "$OUT" -d "$OUT" tools/WideMasteryTest.java tools/PaceHistoryTest.java tools/BalanceMatrix.java tools/CutPace.java
java -cp "$OUT" br.com.mineflux.client.WideMasteryTest
java -cp "$OUT" PaceHistoryTest
java -Xmx384m -cp "$OUT" CutPace 16
javac -encoding UTF-8 -cp "$OUT" -d "$OUT" tools/HeritageTest.java tools/RoutePace.java
java -Xmx512m -cp "$OUT" HeritageTest
ROUTE_PACE_OUTPUT=$(java -Xmx384m -cp "$OUT" RoutePace 16)
printf '%s\n' "$ROUTE_PACE_OUTPUT"
if printf '%s\n' "$ROUTE_PACE_OUTPUT" | grep -Eiq '(^|[[:space:]])(NaN|[-+]?Infinity)([[:space:]]|$)'; then
    echo "RoutePace produced a non-finite value" >&2
    exit 1
fi
# Optional deep check with the candidate JAR and its resolved Minecraft/NeoForge runtime classpath.
if [[ -n "${MINEFLUX_RUNTIME_TEST_CLASSPATH:-}" ]]; then
    javac -proc:none -encoding UTF-8 -cp "$MINEFLUX_RUNTIME_TEST_CLASSPATH" -d "$OUT" src/test/java/SanctuaryNbtTest.java
    java -cp "$MINEFLUX_RUNTIME_TEST_CLASSPATH:$OUT" SanctuaryNbtTest
    javac -proc:none -encoding UTF-8 -cp "$MINEFLUX_RUNTIME_TEST_CLASSPATH" -d "$OUT" tools/GauntletLegacyNbtTest.java
    java -cp "$MINEFLUX_RUNTIME_TEST_CLASSPATH:$OUT" GauntletLegacyNbtTest
    javac -proc:none -encoding UTF-8 -cp "$MINEFLUX_RUNTIME_TEST_CLASSPATH:$OUT" -d "$OUT" tools/ProgressionLegacyNbtTest.java
    java -cp "$MINEFLUX_RUNTIME_TEST_CLASSPATH:$OUT" ProgressionLegacyNbtTest
fi

# Triage galerias: rota real da grade, regen e reutilização do slot (sem cliente gráfico).
javac -encoding UTF-8 -cp "$OUT" -d "$OUT" tools/MineWorkfacesTest.java
java -ea -Xmx384m -cp "$OUT" MineWorkfacesTest
