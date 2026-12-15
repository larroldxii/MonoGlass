package com.l4rxi.monoglass

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class StudioRegressionTest {
    @Test fun oldPresetDefaultsAreCompatible(){
        val p=Preset.parse(JSONObject("""{"name":"Old clock","type":"Clock"}"""))
        assertEquals("Clock",p.type);assertEquals("Glass",p.glassStyle)
        assertTrue(p.layers.isEmpty());assertEquals(300,p.canvasWidth)
    }
    @Test fun newVisualSettingsRoundTrip(){
        val l=CanvasLayer.create("Progress").copy(rotation=35,shadow=7,progressStyle="Segments",stroke=9,accent=true)
        val p=Preset(type="Custom",folder="Music",glassStyle="Gradient",gradientStart="#101020",gradientEnd="#222222",gradientAngle=80,canvasWidth=400,canvasHeight=160,layers=listOf(l))
        val out=Preset.parse(JSONObject(p.json().toString()))
        assertEquals(p,out)
    }
    @Test fun layerBoundsAreClamped(){
        val p=CanvasLayer.parse(JSONObject("""{"x":0.9,"y":-4,"width":0.4,"height":3,"rotation":999,"shadow":-2}"""))
        assertEquals(.6f,p.x,.0001f);assertEquals(0f,p.y,.0001f);assertEquals(1f,p.height,.0001f);assertEquals(180,p.rotation);assertEquals(0,p.shadow)
    }
    @Test fun importedPathsCannotEscapePrivateDirectory(){
        val l=CanvasLayer.parse(JSONObject("""{"photo":"../secret.jpg","fontFile":"../key.font","iconFile":"/tmp/icon.png","photos":["../file.jpg","abc-def.jpg"]}"""))
        assertEquals("",l.photo);assertEquals("",l.fontFile);assertEquals("",l.iconFile);assertEquals(listOf("abc-def.jpg"),l.photos)
    }
    @Test fun shareRemovesLocationAndSmartHomeActions(){
        val p=Preset(type="Custom",folder="Private",layers=listOf(CanvasLayer.create("Weather").copy(latitude="41",longitude="-87"),CanvasLayer.create("HA control").copy(value="light.kitchen"),CanvasLayer.create("Text").copy(action="Open URL",url="https://example.com")))
        val shared=StudioArchive.shareCopy(p)
        assertEquals("",shared.folder);assertEquals("",shared.layers[0].latitude);assertEquals("",shared.layers[1].value);assertEquals("None",shared.layers[1].action);assertEquals("",shared.layers[2].url)
    }
    @Test fun templatesFitAndHaveUniqueLayers(){
        StudioLibrary.designs.forEach{design->val p=design.build();assertEquals("Custom",p.type);assertTrue(p.layers.size in 1..24);assertEquals(p.layers.size,p.layers.map{it.id}.distinct().size);p.layers.forEach{l->assertTrue(l.x>=0f&&l.y>=0f&&l.x+l.width<=1.00001f&&l.y+l.height<=1.00001f)}}
    }

    @Test fun advancedVisualSettingsRoundTrip(){
        val l=CanvasLayer.create("Shape").copy(shapeStyle="Diamond",mask="Circle",cropZoom=175,cropX=-22,cropY=30,fillEnd="#557799",outline=4,outlineColor="#123456",glow=9,iconTint=true,iconBackground=true,glyph="Music",spin=true)
        val p=Preset(type="Custom",highlight=40,frost=18,innerShade=30,edgeGlow=65,glowColor="#6F9ACC",layers=listOf(l))
        assertEquals(p,Preset.parse(JSONObject(p.json().toString())))
    }
    @Test fun animatedAssetPathsAndCropValuesAreValidated(){
        val l=CanvasLayer.parse(JSONObject("""{"kind":"GIF","gifFile":"../private.gif","cropZoom":700,"cropX":-400,"mask":"unknown","outline":99}"""))
        assertEquals("GIF",l.kind);assertEquals("",l.gifFile);assertEquals(250,l.cropZoom);assertEquals(-100,l.cropX);assertEquals("Rounded",l.mask);assertEquals(12,l.outline)
        val valid=CanvasLayer.create("GIF").copy(gifFile="abc-def.gif")
        assertEquals(valid,CanvasLayer.parse(JSONObject(valid.json().toString())))
    }

    @Test fun quickStylesPreserveDesignContent(){
        val l=CanvasLayer.create("Text").copy(value="Keep this",rotation=20)
        val original=Preset(type="Custom",name="My design",folder="Favorites",layers=listOf(l))
        QuickStyles.names.forEach{style->val styled=QuickStyles.apply(original,style);assertEquals(original.id,styled.id);assertEquals(original.layers,styled.layers);assertEquals(original.folder,styled.folder);assertEquals(original.name,styled.name)}
        val colored=QuickStyles.color(original,"#A9C7F3")
        assertEquals(l.copy(color="#A9C7F3"),colored.layers.first())
        assertEquals(original.id,colored.id)
    }
}
