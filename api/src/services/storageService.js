const crypto = require('crypto');
const { putObject, deleteObject, getPublicUrl, keyFromPublicUrl, isConfigured } = require('../config/r2api');

/** Falha de armazenamento: as rotas respondem 503 em vez de "ok" com link vazio. */
class StorageError extends Error {
    constructor(message) { super(message); this.status = 503; this.expose = true; }
}

const EXT = {
    'image/jpeg': 'jpg', 'image/jpg': 'jpg', 'image/png': 'png', 'image/webp': 'webp', 'image/gif': 'gif',
    'image/svg+xml': 'svg', 'video/mp4': 'mp4', 'video/webm': 'webm',
};

const extFor = (file) => EXT[file.mimetype] || (file.originalname || '').split('.').pop().toLowerCase().replace(/[^a-z0-9]/g, '') || 'bin';

const newName = (file) => `${Date.now()}-${crypto.randomBytes(4).toString('hex')}.${extFor(file)}`;

const uploadFile = async (key, buffer, contentType) => {
    if (!isConfigured()) throw new StorageError('Armazenamento indisponível no momento');
    try {
        await putObject(key, buffer, contentType);
    } catch (err) {
        console.error('[r2] upload falhou:', err.message);
        throw new StorageError('Não foi possível guardar o arquivo');
    }
    return getPublicUrl(key);
};

/** Apaga um arquivo nosso a partir do link público; ignora links de fora. */
const deleteByUrl = async (url) => {
    const key = keyFromPublicUrl(url);
    if (!key) return;
    try { await deleteObject(key); } catch (err) { console.error('[r2] delete falhou:', err.message); }
};

// Pastas por usuário: <pasta>/<userId>/<arquivo>
const uploadUserFile = (folder, userId, file) =>
    uploadFile(`${folder}/${userId}/${newName(file)}`, file.buffer, file.mimetype);

const uploadAvatar = (userId, file) => uploadUserFile('avatars', userId, file);
const uploadActivityImage = (userId, file) => uploadUserFile('posts', userId, file);
const uploadMealPhoto = (userId, file) => uploadUserFile('meals', userId, file);
const uploadActivityVideo = (userId, file) => uploadUserFile('videos', userId, file);

// Arquivos do admin (exercícios, patrocinadores, academia)
const uploadGeneric = (folder, file) => {
    const safe = (file.originalname || 'file').replace(/[^a-zA-Z0-9._-]/g, '');
    return uploadFile(`${folder}/${Date.now()}_${safe}`, file.buffer, file.mimetype);
};

module.exports = {
    StorageError, uploadFile, deleteByUrl,
    uploadAvatar, uploadActivityImage, uploadMealPhoto, uploadActivityVideo, uploadGeneric,
};
