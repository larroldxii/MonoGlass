package com.l4rxi.monoglass

internal object InteractiveCards {
    private fun item(kind:String,small:LayerBox,large:LayerBox,size:Int=15)=CanvasLayer.create(kind).copy(
        x=small.x,y=small.y,width=small.width,height=small.height,wideBox=large,size=size)
    private fun row(i:Int,y:Float,h:Float)=LayerBox(.04f+i*.31f,y,.30f,h)
    private fun wide(i:Int,y:Float,h:Float)=LayerBox(.40f+i*.19f,y,.18f,h)
    private fun player(player:String,tape:Boolean):StudioLibrary.Design {
        val title=player+if(tape)" · Reel deck" else " · Record deck"
        return StudioLibrary.Design(title,"Tap Controls for shuffle, repeat and favorite when supported.","Hi-Fi",false){
            val layers=buildList<CanvasLayer>{
                val hero=item(if(tape)"Progress" else "Album art",LayerBox(.15f,.02f,.70f,.32f),LayerBox(.02f,.05f,.36f,.66f))
                val artwork=if(tape)hero.copy(option="Tape") else hero.copy(spin=true,mask="Circle",option="Deck")
                add(artwork.copy(showWhen="Collapsed",displayOn="Cover"))
                add(artwork.copy(id=java.util.UUID.randomUUID().toString(),displayOn="Unfolded"))
                add(item("Track title",LayerBox(.04f,.35f,.92f,.10f),LayerBox(.40f,.04f,.56f,.16f),20))
                add(item("Artist",LayerBox(.04f,.45f,.92f,.08f),LayerBox(.40f,.20f,.56f,.12f),13))
                add(item("Progress",LayerBox(.24f,.54f,.52f,.09f),LayerBox(.52f,.33f,.32f,.13f)).copy(stroke=3,progressStyle="Dot"))
                listOf("{elapsed}","{remaining}").forEachIndexed{i,token->
                    add(item("Text",LayerBox(.03f+i*.74f,.54f,.20f,.09f),LayerBox(.39f+i*.46f,.33f,.12f,.13f),12)
                        .copy(value=token,font="Mono"))
                }
                listOf("Previous","Play / pause","Next").forEachIndexed{i,kind->
                    add(item(kind,row(i,.64f,.16f),wide(i,.47f,.24f),23))
                }
                // Keep transport available with the controls open. The cover trades artwork for buttons.
                PlayerTools.modes.forEachIndexed{i,mode->
                    add(item("Button",row(i,.09f,.20f),wide(i,.74f,.21f),13)
                        .copy(value=mode,action=mode,showWhen="Expanded"))
                }
                add(item("Button",LayerBox(.19f,.82f,.62f,.15f),LayerBox(.04f,.74f,.32f,.21f),13)
                    .copy(value="Controls  ⇅",action="Toggle details"))
            }
            Preset(name=title,type="Custom",folder="Hi-Fi",wideAt=360,kit=Kit(player=player),layers=layers)
        }
    }
    val designs=listOf(player("Plexamp",false),player("Spotify",true),
        StudioLibrary.Design("Daily focus","Check off habits or open Tools for timers and shortcuts.","Productivity",false){
            val layers=buildList{
                add(item("Text",LayerBox(.04f,.03f,.55f,.16f),LayerBox(.04f,.06f,.29f,.14f),14).copy(value="DAILY FOCUS",weight=600))
                add(item("Button",LayerBox(.62f,.03f,.34f,.16f),LayerBox(.04f,.71f,.29f,.22f),14).copy(value="Tools  ⇅",action="Toggle details"))
                add(item("Countdown",LayerBox(.04f,.20f,.92f,.15f),LayerBox(.04f,.23f,.29f,.40f),18))
                add(item("Checklist",LayerBox(.05f,.36f,.90f,.60f),LayerBox(.39f,.06f,.56f,.88f),16)
                    .copy(option="Daily habit",showWhen="Collapsed",value="[ ] Plan the day\n[ ] Focus session\n[ ] Take a walk").today())
                listOf("5 min","15 min","25 min","Wi-Fi","Sound","Display").forEachIndexed{i,label->
                    add(item("Button",row(i%3,.38f+i/3*.30f,.26f),wide(i%3,.10f+i/3*.43f,.37f),14)
                        .copy(value=label,showWhen="Expanded",action=if(i<3)"Timer · $label" else "Open settings",
                            option=if(i>=3)label else ""))
                }
            }
            Preset(name="Daily focus",type="Custom",folder="Productivity",wideAt=360,layers=layers)
        })
}
