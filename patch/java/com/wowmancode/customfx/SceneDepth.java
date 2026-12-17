package com.wowmancode.customfx;

import android.graphics.*;
import android.widget.*;
import com.alightcreative.app.motion.scene.*;
import com.alightcreative.app.motion.scene.userparam.KeyableUserParameterValue;
import com.alightcreative.app.motion.scene.visualeffect.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Render copies only. The scene, selection, effect IDs and undo stack stay untouched. */
@SuppressWarnings({"unchecked","rawtypes"})
public final class SceneDepth {
    private static final String PARTICLES = "com.wowmancode.internal.particles";
    private static final Map<String,String> names = new ConcurrentHashMap<>();

    public static void remember(String id, String name) {
        if (name == null || name.trim().isEmpty()) names.remove(id);
        else names.put(id, name);
    }

    public static void recent(TextView view, String localized, String id) {
        String name = names.get(id);
        view.setText(name == null ? localized : name);
        view.setVisibility(android.view.View.VISIBLE);
    }

    public static void shape(List options, h1.f0 shape) {
        if ("com.alightcreative.shapes.rect".equals(shape.a()))
            options.add(0, new h1.f0(shape.b(), shape.c(), PARTICLES));
    }

    public static void icon(ImageView view, List options, int index) {
        if (!PARTICLES.equals(((h1.f0) options.get(index)).a())) {
            view.setContentDescription(null);
            return;
        }
        Bitmap image = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(image);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(0xff59dec8);
        for (int i=0; i<9; i++)
            canvas.drawCircle(19 + (i*37)%85, 13 + (i*23)%64, 4 + i%6, paint);
        paint.setTextSize(24);
        paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText("3D",60,108,paint);
        view.setImageBitmap(image);
        view.setContentDescription("3D Particles");
    }

    private static void put(Map params, String key, float value) {
        params.put(key, new KeyableUserParameterValue((KeyableFloat) KeyableKt.keyable(value)));
    }

    public static SceneElement create(SceneElement element, h1.f0 shape) {
        if (!PARTICLES.equals(shape.a())) return element;
        Map params = new LinkedHashMap();
        put(params,"amount",64); put(params,"spreadZ",600); put(params,"radius",4);
        put(params,"variation",0.65f); put(params,"speedX",4); put(params,"speedY",-18);
        put(params,"drift",12); put(params,"frequency",1); put(params,"softness",0.3f);
        put(params,"opacity",1); put(params,"twinkle",0.25f); put(params,"seed",1);
        put(params,"red",0.6f); put(params,"green",0.9f); put(params,"blue",1);
        long id = VisualEffectKt.nextEffectInstanceId();
        KeyableVisualEffectRef fx = new KeyableVisualEffectRef(PARTICLES,id,params,0,false,false,Collections.emptySet());
        SceneElement emitter = Transform3dCopies.particles(element, Collections.singletonMap(id,fx), Collections.singletonList(id));
        return Transform3dUi.withKeyable(emitter,2,KeyableKt.keyable(0f));
    }

    private static float value(KeyableVisualEffectRef fx, String key, float time, float fallback) {
        if (fx == null || fx.getHidden()) return fallback;
        KeyableUserParameterValue p = (KeyableUserParameterValue) fx.getParameters().get(key);
        if (p == null || p.getFloatValue() == null) return fallback;
        return ((Number) KeyableKt.valueAtTime(p.getFloatValue(),time)).floatValue();
    }

    private static SceneElement replace(SceneElement el, KeyableVisualEffectRef old, Map params) {
        Map effects = new LinkedHashMap(el.getVisualEffects());
        long id = old.getInstanceId();
        effects.put(id, new KeyableVisualEffectRef(old.getId(),id,params,old.getRenderGroup(),
            old.getLocallyApplied(),old.getHidden(),old.getDisabledRenderGroups()));
        return Transform3dCopies.effects(el,effects,el.getVisualEffectOrder());
    }

    private static final class Plane {
        final SceneElement layer;
        final float depth;
        final boolean tilted;
        Plane(SceneElement el, float z, boolean tilt) { layer=el; depth=z; tilted=tilt; }

        SceneElement band(float low, float high) {
            KeyableVisualEffectRef fx = Transform3dUi.effect(layer);
            Map params = new LinkedHashMap(fx.getParameters());
            put(params,"clipLow",low);
            put(params,"clipHigh",high);
            return replace(layer,fx,params);
        }
    }

    private static void expand(List<Plane> planes, SceneElement el, int ms) {
        KeyableVisualEffectRef transform = Transform3dUi.effect(el);
        KeyableVisualEffectRef particles = null;
        for (Object obj : el.getVisualEffects().values()) {
            KeyableVisualEffectRef fx = (KeyableVisualEffectRef)obj;
            if (PARTICLES.equals(fx.getId()) && !fx.getHidden()) particles=fx;
        }
        float time = SceneElementKt.fractionalTime(el,ms);
        float z = value(transform,"depth",time,0);
        boolean tilt = value(transform,"rotateX",time,0)%180 != 0 || value(transform,"rotateY",time,0)%180 != 0;
        if (particles == null) {
            planes.add(new Plane(el,z,tilt));
            return;
        }
        int count = Math.max(1,Math.min(256,Math.round(value(particles,"amount",time,64))));
        float spread = value(particles,"spreadZ",time,600);
        float seed = value(particles,"seed",time,1);
        int slices = Math.min(count,8);
        for (int i=0; i<slices; i++) {
            float depth = z + spread*((i+0.5f)/slices-0.5f);
            Map params = new LinkedHashMap(particles.getParameters());
            put(params,"amount",(count+slices-i-1)/slices);
            put(params,"seed",seed+i*101);
            SceneElement slice = replace(el,particles,params);
            slice = Transform3dUi.withKeyable(slice,2,KeyableKt.keyable(depth));
            planes.add(new Plane(slice,depth,tilt));
        }
    }

    private static boolean visible(SceneElement el, int ms, Long solo) {
        return ms >= el.getStartTime() && ms < el.getEndTime()
            && (solo == null ? !el.getHidden() : el.getId() == solo.longValue());
    }

    public static List order(List layers, int ms, Long solo) {
        boolean active = false;
        for (Object obj : layers) {
            SceneElement el = (SceneElement)obj;
            if (!visible(el,ms,solo)) continue;
            for (Object ref : el.getVisualEffects().values()) {
                String id = ((KeyableVisualEffectRef)ref).getId();
                if (Transform3dUi.EFFECT.equals(id) || PARTICLES.equals(id)) { active=true; break; }
            }
            if (active) break;
        }
        if (!active) return layers;
        List<Plane> planes = new ArrayList<>();
        for (Object obj : layers) {
            SceneElement el = (SceneElement)obj;
            if (visible(el,ms,solo)) expand(planes,el,ms);
        }
        // Stable far-to-near compositing preserves timeline order at equal depths.
        Collections.sort(planes,(a,b) -> Float.compare(b.depth,a.depth));
        List<SceneElement> result = new ArrayList<>();
        List<Plane> tilted = new ArrayList<>();
        TreeSet<Float> cuts = new TreeSet<>(Collections.reverseOrder());
        for (Plane p : planes) {
            if (p.tilted) tilted.add(p);
            else cuts.add(p.depth);
        }
        // Slices of a lone emitter share orientation and never intersect.
        boolean sameLayer = true;
        for (Plane p : tilted) if (p.layer.getId()!=tilted.get(0).layer.getId()) sameLayer=false;
        if (tilted.isEmpty() || (sameLayer && cuts.isEmpty())) {
            for (Plane p : planes) result.add(p.layer);
            return result;
        }
        // Exact intersections with parallel planes. Bound the extra passes for
        // pairs of tilted planes by sampling additional common depth intervals.
        if (!sameLayer) {
            int steps = Math.min(8,48/tilted.size()/tilted.size());
            for (Plane p : tilted) {
                cuts.add(p.depth);
                for (int i=1; i<=steps; i++) {
                    cuts.add(p.depth+10*i*i);
                    cuts.add(p.depth-10*i*i);
                }
            }
        }
        // Limit repeated full-layer renders on dense timelines. Group nearby
        // depths when there are more cuts than the per-frame budget permits.
        int maxCuts = 64 / tilted.size();
        if (cuts.size() > maxCuts) {
            List<Float> sorted = new ArrayList<>(cuts);
            cuts.clear();
            for (int i=1; i<=maxCuts; i++) cuts.add(sorted.get(i*sorted.size()/(maxCuts+1)));
        }
        float high = 1e7f;
        cuts.add(-1e7f);
        for (float low : cuts) {
            for (Plane p : planes) {
                if (p.tilted) result.add(p.band(low,high));
                else if (p.depth>low && p.depth<high) result.add(p.layer);
            }
            for (Plane p : planes) if (!p.tilted && p.depth==low) result.add(p.layer);
            high=low;
        }
        return result;
    }
}
