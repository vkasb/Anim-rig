package com.example

import androidx.compose.ui.geometry.Offset
import com.example.data.ManifestSerializer
import com.example.model.BoneId
import com.example.model.CustomBoneConfig
import com.example.model.PartSlot
import com.example.model.PreviewAnim
import com.example.model.RigTemplates
import com.example.model.SceneConfig
import com.example.model.SmartOverlap
import com.example.model.StudioCategory
import com.example.model.VehicleProject
import com.example.model.ViewRigData
import com.example.model.ViewSide
import com.example.rig.RigEngine
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RigForgeUnitTest {

    @Test
    fun smartOverlap_hidesSplitPartsWhenFullEnabled_andViceVersa() {
        val initial = RigTemplates.defaultParts(StudioCategory.HUMAN)
        val withFullArmL = SmartOverlap.applySmartOverlap(
            parts = initial.map { if (it.slot == PartSlot.FULL_ARM_L) it.copy(visible = true) else it },
            changedSlot = PartSlot.FULL_ARM_L,
            isNowVisible = true,
        )
        assertTrue(withFullArmL.first { it.slot == PartSlot.FULL_ARM_L }.visible)
        assertFalse(withFullArmL.first { it.slot == PartSlot.UPPER_ARM_L }.visible)
        assertFalse(withFullArmL.first { it.slot == PartSlot.LOWER_ARM_L }.visible)
        assertFalse(withFullArmL.first { it.slot == PartSlot.HAND_L }.visible)

        val backToSplit = SmartOverlap.applySmartOverlap(
            parts = withFullArmL.map { if (it.slot == PartSlot.LOWER_ARM_L) it.copy(visible = true) else it },
            changedSlot = PartSlot.LOWER_ARM_L,
            isNowVisible = true,
        )
        assertFalse(backToSplit.first { it.slot == PartSlot.FULL_ARM_L }.visible)
        assertTrue(backToSplit.first { it.slot == PartSlot.LOWER_ARM_L }.visible)
    }

    @Test
    fun rigEngine_rotatesChildOffsetsInParentLocalFrame() {
        val base = RigTemplates.createProject(StudioCategory.HUMAN).sideView
        val rigHeight = 400f
        val anchor = Offset(200f, 200f)

        val unrotated = RigEngine.solveRig(
            viewRig = base.copy(boneRotations = mapOf(BoneId.TORSO to 0f)),
            category = StudioCategory.HUMAN,
            viewSide = ViewSide.SIDE,
            anchorOrigin = anchor,
            rigHeightPx = rigHeight,
            anim = PreviewAnim.IDLE,
            timeSec = 0f,
            applyAnimation = false,
        )
        val rotated90 = RigEngine.solveRig(
            viewRig = base.copy(boneRotations = mapOf(BoneId.TORSO to 90f)),
            category = StudioCategory.HUMAN,
            viewSide = ViewSide.SIDE,
            anchorOrigin = anchor,
            rigHeightPx = rigHeight,
            anim = PreviewAnim.IDLE,
            timeSec = 0f,
            applyAnimation = false,
        )

        val torsoOrigin = unrotated.bones[BoneId.TORSO]!!.origin
        val neckVec0 = unrotated.bones[BoneId.NECK]!!.origin - torsoOrigin
        val neckVec90 = rotated90.bones[BoneId.NECK]!!.origin - torsoOrigin

        // Rotating torso by +90° CW must map (x, y) -> (-y, x)
        assertTrue("Expected x to rotate from -y", abs(neckVec90.x - (-neckVec0.y)) < 0.5f)
        assertTrue("Expected y to rotate from x", abs(neckVec90.y - neckVec0.x) < 0.5f)
    }

    @Test
    fun rigEngine_appliesFullLimbPartOffsetInBoneLocalFrame() {
        val base = RigTemplates.createProject(StudioCategory.HUMAN).sideView.updatePart(PartSlot.FULL_ARM_L) {
            it.copy(visible = true, offsetXNorm = 0.0f, offsetYNorm = 0.1f)
        }.setBoneRotation(BoneId.UPPER_ARM_L, 90f)

        val solved = RigEngine.solveRig(
            viewRig = base,
            category = StudioCategory.HUMAN,
            viewSide = ViewSide.SIDE,
            anchorOrigin = Offset(200f, 200f),
            rigHeightPx = 400f,
            anim = PreviewAnim.IDLE,
            timeSec = 0f,
            applyAnimation = false,
        )
        val bone = solved.bones[BoneId.UPPER_ARM_L]!!
        val part = base.getPart(PartSlot.FULL_ARM_L)
        val projected = solved.projectPartOrigin(part)
        val delta = projected - bone.origin
        // Offset magnitude must stay exactly 0.1 * 400 = 40px and follow bone rotation
        assertTrue(abs(delta.getDistance() - 40f) < 0.5f)
        assertTrue(abs(delta.x) > 35f) // Rotated horizontally near 90°
    }

    @Test
    fun manifestV4_matchesExactSchemaAndPathRules() {
        val project = RigTemplates.createProject(StudioCategory.HUMAN).copy(
            name = "Raju",
            roleTag = "Hero",
            defaultFrontView = false,
        ).updateView(ViewSide.SIDE) { view ->
            view.updatePart(PartSlot.HEAD) { it.copy(localAssetId = "head_id_1", useVectorFallback = false) }
                .setBoneScale(BoneId.HEAD, 5.0f) // Must clamp to 3.0
                .copy(
                    customBones = listOf(
                        CustomBoneConfig(id = "cb1", name = "Scarf", parentBone = BoneId.NECK, localAssetId = "scarf_id")
                    )
                )
        }.updateView(ViewSide.FRONT) { view ->
            view.updatePart(PartSlot.HEAD) { it.copy(localAssetId = "front_head_id", useVectorFallback = false) }
        }

        val result = ManifestSerializer.buildCharacterManifestV4(project)
        val json = JSONObject(result.manifestJson)
        assertEquals("CHARACTER", json.getString("packType"))
        assertEquals(4, json.getInt("version"))
        assertEquals("Raju", json.getString("name"))
        assertEquals("HUMAN", json.getString("categoryKind"))
        assertFalse(json.getBoolean("defaultFrontView"))
        assertEquals(2, json.getJSONArray("availableViews").length())
        assertEquals(ViewRigData.MAX_BONE_SCALE.toDouble(), json.getJSONObject("boneScales").getDouble("HEAD"), 0.001)

        // Check exact file path conventions
        val entryPaths = result.assetEntries.map { it.first }
        assertTrue(entryPaths.any { it == "assets/part_0_head.png" })
        assertTrue(entryPaths.any { it == "assets/cbone_0.png" })
        assertTrue(entryPaths.any { it == "assets/front/part_0_head.png" })
        assertTrue(entryPaths.any { it == "assets/side/part_0_head.png" })
        assertTrue(entryPaths.none { it.contains("..") || it.contains("\\") })

        // Verify Scene v1 manifest
        val sceneJson = JSONObject(ManifestSerializer.buildSceneManifestV1(SceneConfig(name = "Market")))
        assertEquals("SCENE", sceneJson.getString("packType"))
        assertEquals(1, sceneJson.getInt("version"))
        assertEquals("assets/scene_bg.png", sceneJson.getString("assetEntry"))

        // Verify Vehicle config JSON
        val (vehJsonStr, vehEntries) = ManifestSerializer.buildVehicleConfigJson(
            VehicleProject(name = "Jeep", bodyAssetId = "body_asset")
        )
        val vehJson = JSONObject(vehJsonStr)
        assertEquals("Jeep", vehJson.getString("name"))
        assertEquals("body.png", vehJson.getString("bodyImage"))
        assertTrue(vehEntries.any { it.first == "body.png" })
    }

    @Test
    fun rigEngine_chainsChildStartToParentEndWhenResized() {
        val base = RigTemplates.createProject(StudioCategory.HUMAN).sideView
            .setBoneScale(BoneId.UPPER_ARM_L, 1.85f)
            .setBoneRotation(BoneId.UPPER_ARM_L, 35f)
            .setBoneScale(BoneId.LOWER_ARM_L, 1.4f)
            .setBoneRotation(BoneId.LOWER_ARM_L, -25f)

        val solved = RigEngine.solveRig(
            viewRig = base,
            category = StudioCategory.HUMAN,
            viewSide = ViewSide.SIDE,
            anchorOrigin = Offset(200f, 200f),
            rigHeightPx = 400f,
            anim = PreviewAnim.IDLE,
            timeSec = 0f,
            applyAnimation = false,
        )

        val upperEnd = solved.bones[BoneId.UPPER_ARM_L]!!.end
        val lowerStart = solved.bones[BoneId.LOWER_ARM_L]!!.origin
        assertTrue("LOWER_ARM_L must stay attached to UPPER_ARM_L end", (lowerStart - upperEnd).getDistance() < 0.5f)

        val lowerEnd = solved.bones[BoneId.LOWER_ARM_L]!!.end
        val handStart = solved.bones[BoneId.HAND_L]!!.origin
        assertTrue("HAND_L must stay attached to LOWER_ARM_L end", (handStart - lowerEnd).getDistance() < 0.5f)
    }

    @Test
    fun rigEngine_endpointDragMovesBoneTipAndChildJointTogether() {
        val base = RigTemplates.createProject(StudioCategory.HUMAN).sideView
        val solvedBefore = RigEngine.solveRig(
            viewRig = base,
            category = StudioCategory.HUMAN,
            viewSide = ViewSide.SIDE,
            anchorOrigin = Offset(200f, 300f),
            rigHeightPx = 400f,
            anim = PreviewAnim.IDLE,
            timeSec = 0f,
            applyAnimation = false,
        )

        val desiredTip = solvedBefore.bones[BoneId.TORSO]!!.end + Offset(28f, -32f)
        val (newScale, newRot) = RigEngine.solveEndpointToScaleAndRotation(
            boneId = BoneId.TORSO,
            newTipScreenPos = desiredTip,
            solvedRig = solvedBefore,
            category = StudioCategory.HUMAN,
            viewSide = ViewSide.SIDE,
        )!!

        val updated = base.setBoneScale(BoneId.TORSO, newScale).setBoneRotation(BoneId.TORSO, newRot)
        val solvedAfter = RigEngine.solveRig(
            viewRig = updated,
            category = StudioCategory.HUMAN,
            viewSide = ViewSide.SIDE,
            anchorOrigin = Offset(200f, 300f),
            rigHeightPx = 400f,
            anim = PreviewAnim.IDLE,
            timeSec = 0f,
            applyAnimation = false,
        )

        val torsoAfter = solvedAfter.bones[BoneId.TORSO]!!
        val neckAfter = solvedAfter.bones[BoneId.NECK]!!
        assertTrue("TORSO tip should match dragged tip", (torsoAfter.end - desiredTip).getDistance() < 1.0f)
        assertTrue("NECK origin must stay locked to TORSO tip", (neckAfter.origin - torsoAfter.end).getDistance() < 0.5f)
        assertTrue(
            "TORSO start must stay locked",
            (torsoAfter.origin - solvedBefore.bones[BoneId.TORSO]!!.origin).getDistance() < 0.5f,
        )
    }

    @Test
    fun rigEngine_connectorBonesChainShouldersAndHipsWithoutSpinningLimbs() {
        val base = RigTemplates.createProject(StudioCategory.HUMAN).sideView
        val solvedBefore = RigEngine.solveRig(
            viewRig = base,
            category = StudioCategory.HUMAN,
            viewSide = ViewSide.SIDE,
            anchorOrigin = Offset(200f, 300f),
            rigHeightPx = 400f,
            anim = PreviewAnim.IDLE,
            timeSec = 0f,
            applyAnimation = false,
        )

        // Verify initial zero-gap continuity on both shoulders and hips
        val torsoEnd = solvedBefore.bones[BoneId.TORSO]!!.end
        assertTrue((solvedBefore.bones[BoneId.CLAVICLE_L]!!.origin - torsoEnd).getDistance() < 0.5f)
        assertTrue((solvedBefore.bones[BoneId.CLAVICLE_R]!!.origin - torsoEnd).getDistance() < 0.5f)
        assertTrue((solvedBefore.bones[BoneId.UPPER_ARM_L]!!.origin - solvedBefore.bones[BoneId.CLAVICLE_L]!!.end).getDistance() < 0.5f)
        assertTrue((solvedBefore.bones[BoneId.UPPER_ARM_R]!!.origin - solvedBefore.bones[BoneId.CLAVICLE_R]!!.end).getDistance() < 0.5f)

        val rootOrigin = solvedBefore.bones[BoneId.ROOT]!!.origin
        assertTrue((solvedBefore.bones[BoneId.HIP_L]!!.origin - rootOrigin).getDistance() < 0.5f)
        assertTrue((solvedBefore.bones[BoneId.HIP_R]!!.origin - rootOrigin).getDistance() < 0.5f)
        assertTrue((solvedBefore.bones[BoneId.UPPER_LEG_L]!!.origin - solvedBefore.bones[BoneId.HIP_L]!!.end).getDistance() < 0.5f)
        assertTrue((solvedBefore.bones[BoneId.UPPER_LEG_R]!!.origin - solvedBefore.bones[BoneId.HIP_R]!!.end).getDistance() < 0.5f)

        // Drag CLAVICLE_R endpoint outward: UPPER_ARM_R origin must follow while keeping its world angle!
        val desiredShoulder = solvedBefore.bones[BoneId.CLAVICLE_R]!!.end + Offset(30f, -10f)
        val (clavScale, clavRot) = RigEngine.solveEndpointToScaleAndRotation(
            boneId = BoneId.CLAVICLE_R,
            newTipScreenPos = desiredShoulder,
            solvedRig = solvedBefore,
            category = StudioCategory.HUMAN,
            viewSide = ViewSide.SIDE,
        )!!
        val solvedAfter = RigEngine.solveRig(
            viewRig = base.setBoneScale(BoneId.CLAVICLE_R, clavScale).setBoneRotation(BoneId.CLAVICLE_R, clavRot),
            category = StudioCategory.HUMAN,
            viewSide = ViewSide.SIDE,
            anchorOrigin = Offset(200f, 300f),
            rigHeightPx = 400f,
            anim = PreviewAnim.IDLE,
            timeSec = 0f,
            applyAnimation = false,
        )
        assertTrue((solvedAfter.bones[BoneId.CLAVICLE_R]!!.end - desiredShoulder).getDistance() < 1.0f)
        assertTrue((solvedAfter.bones[BoneId.UPPER_ARM_R]!!.origin - solvedAfter.bones[BoneId.CLAVICLE_R]!!.end).getDistance() < 0.5f)
        assertEquals(
            solvedBefore.bones[BoneId.UPPER_ARM_R]!!.worldFrameAngleDeg,
            solvedAfter.bones[BoneId.UPPER_ARM_R]!!.worldFrameAngleDeg,
            0.05f,
        )

        // Drag HIP_L endpoint: UPPER_LEG_L follows without detaching or spinning sideways
        val desiredHip = solvedBefore.bones[BoneId.HIP_L]!!.end + Offset(-20f, 12f)
        val (hipScale, hipRot) = RigEngine.solveEndpointToScaleAndRotation(
            boneId = BoneId.HIP_L,
            newTipScreenPos = desiredHip,
            solvedRig = solvedBefore,
            category = StudioCategory.HUMAN,
            viewSide = ViewSide.SIDE,
        )!!
        val solvedHipAfter = RigEngine.solveRig(
            viewRig = base.setBoneScale(BoneId.HIP_L, hipScale).setBoneRotation(BoneId.HIP_L, hipRot),
            category = StudioCategory.HUMAN,
            viewSide = ViewSide.SIDE,
            anchorOrigin = Offset(200f, 300f),
            rigHeightPx = 400f,
            anim = PreviewAnim.IDLE,
            timeSec = 0f,
            applyAnimation = false,
        )
        assertTrue((solvedHipAfter.bones[BoneId.HIP_L]!!.end - desiredHip).getDistance() < 1.0f)
        assertTrue((solvedHipAfter.bones[BoneId.UPPER_LEG_L]!!.origin - solvedHipAfter.bones[BoneId.HIP_L]!!.end).getDistance() < 0.5f)
        assertEquals(
            solvedBefore.bones[BoneId.UPPER_LEG_L]!!.worldFrameAngleDeg,
            solvedHipAfter.bones[BoneId.UPPER_LEG_L]!!.worldFrameAngleDeg,
            0.05f,
        )
    }

    @Test
    fun partLayerOrder_leftArmBehindLegs_andLeftLegBehindRightLeg() {
        val leftArmMax = listOf(
            PartSlot.UPPER_ARM_L, PartSlot.LOWER_ARM_L, PartSlot.FULL_ARM_L, PartSlot.HAND_L
        ).maxOf { it.defaultLayer }
        val leftLegMin = listOf(
            PartSlot.UPPER_LEG_L, PartSlot.LOWER_LEG_L, PartSlot.FULL_LEG_L, PartSlot.FOOT_L
        ).minOf { it.defaultLayer }
        val leftLegMax = listOf(
            PartSlot.UPPER_LEG_L, PartSlot.LOWER_LEG_L, PartSlot.FULL_LEG_L, PartSlot.FOOT_L
        ).maxOf { it.defaultLayer }
        val rightLegMin = listOf(
            PartSlot.UPPER_LEG_R, PartSlot.LOWER_LEG_R, PartSlot.FULL_LEG_R, PartSlot.FOOT_R
        ).minOf { it.defaultLayer }

        assertTrue("Left arm must be strictly behind left leg", leftArmMax < leftLegMin)
        assertTrue("Left leg must be strictly behind right leg", leftLegMax < rightLegMin)
        assertTrue("Right leg must be behind torso", PartSlot.FOOT_R.defaultLayer < PartSlot.TORSO.defaultLayer)
    }

    @Test
    fun humanRestPose_legsDoNotCross_andFacePartsAlignVertically() {
        val project = RigTemplates.createProject(StudioCategory.HUMAN)
        val solved = RigEngine.solveRig(
            viewRig = project.sideView,
            category = StudioCategory.HUMAN,
            viewSide = ViewSide.SIDE,
            anchorOrigin = Offset(200f, 300f),
            rigHeightPx = 400f,
            anim = PreviewAnim.IDLE,
            timeSec = 0f,
            applyAnimation = false,
        )

        // Left leg stays strictly to the left of right leg along hip, knee, and ankle
        assertTrue(solved.bones[BoneId.HIP_L]!!.end.x < solved.bones[BoneId.HIP_R]!!.end.x)
        assertTrue(solved.bones[BoneId.UPPER_LEG_L]!!.end.x < solved.bones[BoneId.UPPER_LEG_R]!!.end.x)
        assertTrue(solved.bones[BoneId.LOWER_LEG_L]!!.end.x < solved.bones[BoneId.LOWER_LEG_R]!!.end.x)

        // Face parts vertical order: Hair (highest / lowest Y) above Eyes above Mouth above Neck/Chin
        val hairY = solved.projectPartOrigin(project.sideView.getPart(PartSlot.HAIR)).y
        val eyesY = solved.projectPartOrigin(project.sideView.getPart(PartSlot.EYES)).y
        val mouthY = solved.projectPartOrigin(project.sideView.getPart(PartSlot.MOUTH)).y
        val neckY = solved.bones[BoneId.HEAD]!!.origin.y
        assertTrue("Hair ($hairY) should sit above Eyes ($eyesY)", hairY < eyesY)
        assertTrue("Eyes ($eyesY) should sit above Mouth ($mouthY)", eyesY < mouthY)
        assertTrue("Mouth ($mouthY) should sit above Chin/Neck ($neckY)", mouthY < neckY)
    }

    @Test
    fun customBones_chainFromParentEnd_andSerializeCleanly() {
        val cb1 = CustomBoneConfig(
            id = "chain_1",
            name = "Link 1",
            parentBone = BoneId.HEAD,
            parentCustomBoneId = null,
            attachToParentEnd = true,
            lengthNorm = 0.12f,
            angleDeg = 20f,
        )
        val cb2 = CustomBoneConfig(
            id = "chain_2",
            name = "Link 2",
            parentBone = BoneId.HEAD,
            parentCustomBoneId = "chain_1",
            attachToParentEnd = true,
            lengthNorm = 0.10f,
            angleDeg = 30f,
        )
        val project = RigTemplates.createProject(StudioCategory.HUMAN).updateView(ViewSide.SIDE) {
            it.copy(customBones = listOf(cb1, cb2))
        }
        val solved = RigEngine.solveRig(
            viewRig = project.sideView,
            category = StudioCategory.HUMAN,
            viewSide = ViewSide.SIDE,
            anchorOrigin = Offset(200f, 300f),
            rigHeightPx = 400f,
            anim = PreviewAnim.IDLE,
            timeSec = 0f,
            applyAnimation = false,
        )
        val s1 = solved.customBones.first { it.config.id == "chain_1" }
        val s2 = solved.customBones.first { it.config.id == "chain_2" }
        assertTrue("Link 1 must attach to HEAD.end", (s1.origin - solved.bones[BoneId.HEAD]!!.end).getDistance() < 0.5f)
        assertTrue("Link 2 must attach to Link 1.end", (s2.origin - s1.end).getDistance() < 0.5f)

        // Serialization round-trip preserves chaining metadata
        val manifest = ManifestSerializer.buildCharacterManifestV4(project)
        val parsed = ManifestSerializer.parseCharacterManifest(manifest.manifestJson) { null }
        val p2 = parsed.sideView.customBones.first { it.id == "chain_2" }
        assertEquals("chain_1", p2.parentCustomBoneId)
        assertTrue(p2.attachToParentEnd)
    }
}

