#define STB_IMAGE_IMPLEMENTATION
#define STBI_ONLY_JPEG
#define STBI_NO_SIMD
#define STBI_MAX_DIMENSIONS 16384
#include "stb_image.h"
#include <stdint.h>
int vm_dims(const unsigned char *src,int len,int *w,int *h){
    int n;
    if(!stbi_info_from_memory(src,len,w,h,&n)||*w<1||*h<1||*w>16384||*h>16384) return 0;
    return (int64_t)*w * *h<=24000000 && *w<=40* *h && *h<=40* *w;
}
unsigned char *vm_rgb(const unsigned char *src,int len,int *w,int *h){
    int n;
    if(!vm_dims(src,len,w,h)) return NULL;
    return stbi_load_from_memory(src,len,w,h,&n,3);
}
void vm_free(void *p){stbi_image_free(p);}
#ifdef __ANDROID__
#include <jni.h>
#include <android/bitmap.h>
JNIEXPORT jintArray JNICALL Java_org_visionmachine_agriclinic_CanonicalJpeg_dims(JNIEnv *env,jobject self,jbyteArray data){
    jint wh[2]={0,0}; jsize sz=(*env)->GetArrayLength(env,data);
    jbyte *bytes=(*env)->GetByteArrayElements(env,data,NULL);if(!bytes)return NULL;
    int valid=vm_dims((unsigned char*)bytes,sz,&wh[0],&wh[1]);
    (*env)->ReleaseByteArrayElements(env,data,bytes,JNI_ABORT);if(!valid)return NULL;
    jintArray output=(*env)->NewIntArray(env,2);if(output)(*env)->SetIntArrayRegion(env,output,0,2,wh);return output;
}
JNIEXPORT jboolean JNICALL Java_org_visionmachine_agriclinic_CanonicalJpeg_fill(JNIEnv *env,jobject self,jbyteArray data,jobject target){
    AndroidBitmapInfo info;void *pixels;
    if(AndroidBitmap_getInfo(env,target,&info)!=0||info.format!=ANDROID_BITMAP_FORMAT_RGBA_8888)return JNI_FALSE;
    jsize len=(*env)->GetArrayLength(env,data);jbyte *bytes=(*env)->GetByteArrayElements(env,data,NULL);
    if(!bytes)return JNI_FALSE;
    int w,h;unsigned char *rgb=vm_rgb((unsigned char*)bytes,len,&w,&h);
    (*env)->ReleaseByteArrayElements(env,data,bytes,JNI_ABORT);
    if(!rgb)return JNI_FALSE;
    if(info.width!=w||info.height!=h||AndroidBitmap_lockPixels(env,target,&pixels)!=0){vm_free(rgb);return JNI_FALSE;}
    for(int y=0;y<h;y++){
        unsigned char *row=(unsigned char*)pixels+y*info.stride;
        for(int x=0;x<w;x++){int i=3*(y*w+x);row[4*x]=rgb[i];row[4*x+1]=rgb[i+1];row[4*x+2]=rgb[i+2];row[4*x+3]=255;}
    }
    AndroidBitmap_unlockPixels(env,target);vm_free(rgb);return JNI_TRUE;
}
#endif
